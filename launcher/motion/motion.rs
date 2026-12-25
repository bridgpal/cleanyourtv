//! Allocation-free light texture for the Chromecast. Stars and mountains stay at display resolution.
#![cfg_attr(target_os = "android", no_std)]

mod scenes;

use core::f32::consts::{FRAC_PI_2, PI, TAU};

#[cfg(target_os = "android")]
#[panic_handler]
fn panic(_: &core::panic::PanicInfo) -> ! {
    loop {
        core::hint::spin_loop()
    }
}

// Fold into [-pi/2, pi/2] before evaluating the sine series. The caller wraps time
// at 100 periods, so range reduction is bounded even after weeks of uptime.
fn sin(x: f32) -> f32 {
    let mut a = x - ((x / TAU + 0.5f32.copysign(x)) as i32 as f32) * TAU;
    if a > FRAC_PI_2 {
        a = PI - a;
    }
    if a < -FRAC_PI_2 {
        a = -PI - a;
    }
    let q = a * a;
    a * (1.0 + q * (-1.0 / 6.0 + q * (1.0 / 120.0 + q * (-1.0 / 5040.0 + q / 362880.0))))
}

const fn curtain(d: f32) -> f32 {
    if d <= -4.0 || d >= 74.0 {
        return 0.0;
    }
    let fade = if d > 0.0 { 1.0 - d / 74.0 } else { 1.0 };
    let edge = if d < 2.0 { (d + 4.0) / 6.0 } else { 1.0 };
    edge * fade * fade
}

const LEN: usize = 320 * 180;

// Sample the curtain profile every 1/16 pixel. A power-of-two table includes a
// zero tail so negative offsets wrap to darkness without a branch per pixel.
const fn profile() -> [u16; 4096] {
    let mut lut = [0; 4096];
    let mut n = 0;
    while n < 78 * 16 {
        lut[n] = (curtain(n as f32 / 16.0 - 4.0) * 4096.0 + 0.5) as u16;
        n += 1;
    }
    lut
}
static PROFILE: [u16; 4096] = profile();

fn aurora(pixels: &mut [u32; LEN], t: f32) {
    // Compute each beam once. Keeping a separate pass prevents loop interchange
    // from evaluating the same trigonometry on every scanline.
    let beams: [(usize, usize, u32); 320] = core::array::from_fn(|i| {
        let x = i as f32 / 320.0;
        let fold = 10.0 * sin(13.0 * x - 0.41 * t) + 2.7 * sin(31.0 * x + 0.5 * t + FRAC_PI_2);
        let green = 82.0 + 22.0 * sin(6.0 * x + 0.33 * t + 1.0) + fold;
        let blue = 68.0 + 22.0 * sin(6.0 * x + 0.33 * t) + fold;
        let rays = 0.55
            + 0.18 * sin(x * 13.0 - t * 0.4 + FRAC_PI_2)
            + 0.13 * sin(x * 47.0 + t * 0.9)
            + 0.06 * sin(i as f32 * 2.0 + t);
        let g = ((green + 4.0) * 16.0 + 0.5) as usize;
        let b = ((blue + 4.0) * 16.0 + 0.5) as usize;
        let intensity = (rays * 4096.0 + 0.5) as u32;
        (g, b, intensity)
    });
    for j in 0usize..180 {
        for (i, &(g, b, intensity)) in beams.iter().enumerate() {
            let sample =
                |peak: usize| (PROFILE[peak.wrapping_sub(j * 16) & 4095] as u32 * intensity) >> 12;
            let a = sample(g);
            let b = sample(b);
            let y = j as u32 * 4096 / 145;
            let red = 4 + ((34 * ((y * y) >> 12) + 52 * a + 103 * b) >> 12);
            let green = 7 + ((56 * y + 255 * a + 92 * b) >> 12);
            let blue = 28 + ((72 * y + 177 * a + 255 * b) >> 12);
            pixels[j * 320 + i] = 0xff000000 | (red << 16) | (green.min(255) << 8) | blue.min(255);
        }
    }
}

// Same sampled Gaussian as the Java fallback, evaluated at compile time.
const fn glow() -> [u16; 1025] {
    let mut lut = [0; 1025];
    let mut v = 4096.0;
    let mut i = 0;
    while i <= 1024 {
        lut[i] = (v + 0.5) as u16;
        v *= 0.9922179382602435; // exp(-1/128)
        i += 1;
    }
    lut
}
static GLOW: [u16; 1025] = glow();

fn liquid(pixels: &mut [u32; LEN], t: f32) {
    // Separate x and y terms with sin(a+b). Only 320 columns and 180 rows
    // need trigonometry. The inner loop uses fixed-point (12 fractional bits).
    let columns: [[i32; 8]; 320] = core::array::from_fn(|i| {
        let x = i as f32 / 320.0;
        let u = 0.59 + 0.21 * sin(x * 5.0 + t * 0.47) + 0.12 * sin(x * 7.0 - t * 0.28 + FRAC_PI_2);
        let v = 0.62 + 0.25 * sin(x * 4.5 - t * 0.41 + FRAC_PI_2) + 0.08 * sin(10.0 * x + t * 0.31);
        let m = 0.43 + 0.34 * sin(3.0 * x + t * 0.34 + FRAC_PI_2);
        let mix = 0.5 + 0.5 * sin(4.0 * x + t * 0.28);
        let phase = x * 4.0 + t * 0.5;
        [
            (u * 4096.0) as i32,
            (v * 4096.0) as i32,
            (m * 4096.0) as i32,
            (70.5 + 105.0 * mix) as i32,
            (142.5 - 104.0 * mix) as i32,
            (sin(phase) * 4096.0) as i32,
            (sin(phase + FRAC_PI_2) * 4096.0) as i32,
            (x * 4096.0) as i32,
        ]
    });
    for j in 0..180 {
        let yf = j as f32 / 180.0;
        let y = (yf * 4096.0) as i32;
        let shade = (((0.38 + yf * 1.95).min(1.0)) * (1.0 - 0.26 * yf) * 2048.0) as i32;
        let sy = (sin(yf * 6.0) * 368.64) as i32;
        let cy = (sin(yf * 6.0 + FRAC_PI_2) * 368.64) as i32;
        for (i, &[u, v, m, red, blue, sx, cx, x]) in columns.iter().enumerate() {
            let d = y - u + ((sy * cx + cy * sx) >> 12);
            let bell =
                |dy: i32, k: u32| GLOW[(((dy * dy) as u32 * k) >> 17).min(1024) as usize] as i32;
            let f = bell(d, 12);
            let g = bell(y - v, 22);
            let l = bell(d, 200);
            let r = bell(y - m, 10) * x >> 12;
            let channel = |sum: i32| ((((sum >> 6) * shade) >> 17).min(255)) as u32;
            pixels[j * 320 + i] = 0xff000000
                | (channel(16 * 4096 + f * red + g * 58 + r * 92 + l * 37) << 16)
                | (channel(19 * 4096 + f * 38 + g * 41 + r * 85 + l * 42 + 20 * y) << 8)
                | channel(58 * 4096 + f * blue + g * 53 + r * 80 + l * 41 + 48 * y);
        }
    }
}

#[cfg(not(test))]
mod android {
    use super::*;
    use core::ffi::c_void;
    type Object = *mut c_void;
    type Env = *const *const *const c_void;

    // Both native paths share the same checked boundary. Never call Java or block
    // while the worker's primitive array is pinned.
    unsafe fn with_array<T, const N: usize>(
        env: Env,
        array: Object,
        draw: impl FnOnce(&mut [T; N]),
    ) -> u8 {
        let length: unsafe extern "system" fn(Env, Object) -> i32 =
            core::mem::transmute(*(*env).add(171));
        let acquire: unsafe extern "system" fn(Env, Object, *mut u8) -> *mut [T; N] =
            core::mem::transmute(*(*env).add(222));
        let release: unsafe extern "system" fn(Env, Object, *mut [T; N], i32) =
            core::mem::transmute(*(*env).add(223));
        if array.is_null() || length(env, array) != N as i32 {
            return 0;
        }
        let ptr = acquire(env, array, core::ptr::null_mut());
        if ptr.is_null() {
            return 0;
        }
        draw(&mut *ptr);
        release(env, array, ptr, 0);
        1
    }

    #[no_mangle]
    pub unsafe extern "system" fn Java_com_gathin_tvhome_DayNightWallpaper_renderMotion(
        env: Env,
        _: Object,
        array: Object,
        phase: f32,
        night: u8,
    ) -> u8 {
        with_array(env, array, |pixels| {
            if night != 0 {
                aurora(pixels, phase)
            } else {
                liquid(pixels, phase)
            }
        })
    }

    #[no_mangle]
    pub unsafe extern "system" fn Java_com_gathin_tvhome_DayNightWallpaper_renderScene(
        env: Env,
        _: Object,
        array: Object,
        scene: i32,
        seconds: f64,
    ) -> u8 {
        if !(0..4).contains(&scene) || !seconds.is_finite() || seconds < 0.0 {
            return 0;
        }
        with_array(env, array, |data| scenes::draw(data, scene, seconds))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn wave_accuracy() {
        for i in -65000..130000 {
            let x = i as f32 * 0.01;
            assert!((sin(x) - x.sin()).abs() < 0.0002);
        }
    }
    #[test]
    fn opaque_and_moving() {
        let mut pixels = [0; LEN];
        aurora(&mut pixels, 0.0);
        assert!(pixels.iter().all(|p| p >> 24 == 255));
        let first = pixels;
        aurora(&mut pixels, 2.0);
        assert_ne!(pixels, first);
        liquid(&mut pixels, 0.0);
        assert!(pixels.iter().all(|p| p >> 24 == 255));
        let first = pixels;
        liquid(&mut pixels, 2.0);
        assert_ne!(pixels, first);
    }
}
