//! Coordinates for the hardware canvas. One worker-owned array crosses JNI once per
//! frame. The last 1920 floats hold the scene's stable random samples.
use super::{sin, FRAC_PI_2};
pub const SIZE: usize = 4096;
const SEEDS: usize = SIZE - 1920;

// Positive remainder without a libm dependency. Reduce before converting to f32
// so slow motion is still smooth after days of continuous playback.
fn wrap(x: f64, period: f64) -> f32 {
    (x - (x / period) as i32 as f64 * period) as f32
}

fn wave(x: f64) -> f32 {
    sin(wrap(x, core::f64::consts::TAU))
}

pub fn draw(data: &mut [f32; SIZE], scene: i32, t: f64) {
    let (out, seeds) = data.split_at_mut(SEEDS);
    match scene {
        0 => harbor(out, seeds, t),
        1 => reef(out, t),
        2 => train(out, seeds, t),
        3 => sunset(out, seeds, t),
        _ => {}
    }
}

// 480 rain segments, 43 reflection offsets, then 46 pairs of headlight coordinates.
fn harbor(out: &mut [f32], seeds: &[f32], t: f64) {
    for (p, s) in out.chunks_exact_mut(4).zip(seeds.chunks_exact(4)) {
        let v = t * (196.0 + s[0] * 260.0) as f64;
        let x = wrap(
            (s[1] * 1300.0 + 1300.0) as f64 - wrap(v * 0.21, 1300.0) as f64,
            1300.0,
        );
        let y = wrap((s[2] * 764.0) as f64 + v, 764.0) - 40.0;
        let len = 6.0 + s[0] * 22.0;
        p[0] = x;
        p[1] = y;
        p[2] = x - len * 0.21;
        p[3] = y + len;
    }
    for (i, offset) in out[1920..1963].iter_mut().enumerate() {
        let y = (376 + i * 4) as f64;
        *offset = (wave(y * 13.7 + t * 1.8) + wave(y * 0.42 - t)) * (y - 350.0) as f32 * 0.04;
    }
    // Store each direction contiguously so the canvas can batch headlights by color.
    for (slot, p) in out[1963..2055].chunks_exact_mut(2).enumerate() {
        let i = if slot < 23 {
            slot * 2
        } else {
            (slot - 23) * 2 + 1
        };
        let side = if i & 1 == 0 { 1.0 } else { -1.0 };
        let shift = wrap(t * (42 + i % 9) as f64, 1280.0) * side;
        p[0] = wrap((seeds[i.min(45)] * 1280.0 + shift + 1280.0) as f64, 1280.0);
        p[1] = 313.0 + p[0] * 0.0055 + side * 1.6;
    }
}

// 160 snow positions and one horizontal train offset.
fn train(out: &mut [f32], seeds: &[f32], t: f64) {
    for i in (0..320).step_by(2) {
        let drift = wave(i as f64 + t * 0.36) * 10.0;
        out[i] = wrap(
            (seeds[i] * 1280.0 + drift + 1280.0) as f64 + t * 8.0,
            1280.0,
        );
        out[i + 1] = wrap(
            (seeds[i + 1] * 720.0) as f64 + t * (10 + i % 9) as f64,
            720.0,
        );
    }
    out[320] = wrap(t * 40.0 + 1035.0, 2030.0) - 683.0;
}

// Each row gives the species, center, depth, range, phase, scale and period.
const FISH: [[f32; 7]; 8] = [
    [0., 748., 342., 435., 5.89, 0.82, 68.],
    [3., 750., 169., 487., 2.81, 0.65, 53.],
    [3., 781., 203., 498., 2.68, 0.55, 56.],
    [3., 660., 204., 405., 2.84, 0.46, 54.],
    [4., 632., 304., 518., 6.45, 1.12, 52.],
    [1., 710., 364., 473., 2.62, 1.24, 69.],
    [0., 660., 201., 525., 3.37, 1.28, 77.],
    [2., 541., 429., 438., 6.2, 1.57, 71.],
];

fn reef(out: &mut [f32], t: f64) {
    for (j, &[species, cx, cy, range, phase, scale, period]) in FISH.iter().enumerate() {
        let p = &mut out[j * 7..j * 7 + 7];
        let j = j as f64;
        let a = phase
            + wrap(
                core::f64::consts::TAU * t / period as f64,
                core::f64::consts::TAU,
            )
            + 0.033 * wave(0.53 * t + j);
        let b = wrap(t * 0.32 + j * 4.1, core::f64::consts::TAU);
        let d = sin(a + FRAC_PI_2);
        let s = scale * (1.0 - 0.085 * sin(a));
        // Two Newton iterations approximate 1/sqrt(x) to within 0.000005 relative error.
        let x = d * d + 0.04;
        let mut r = f32::from_bits(0x5f3759df - (x.to_bits() >> 1));
        for _ in 0..2 {
            r *= 1.5 - 0.5 * x * r * r;
        }
        p[0] = species;
        p[1] = (wrap(t * if species == 3.0 { 8.0 } else { 6.0 } + j, 10.0) as u32).min(9) as f32;
        p[2] = cx + range * sin(a);
        p[3] = cy + sin(b) * 18.0 + wave(0.137 * t + j) * 22.0;
        p[4] = 6.0 * sin(b + FRAC_PI_2) * d;
        p[5] = s * (d.abs() * r).max(0.18).copysign(d);
        p[6] = s;
    }
}

// 480 shimmer segments followed by fourteen wing segments.
fn sunset(out: &mut [f32], seeds: &[f32], t: f64) {
    let phase = wrap(t * 1.7, core::f64::consts::TAU);
    let (a, b) = (sin(phase), sin(phase + FRAC_PI_2));
    for (p, s) in out.chunks_exact_mut(4).zip(seeds.chunks_exact(4)) {
        let glint = b * s[2] + a * s[3];
        let w = (1.0 + glint) * s[1];
        let x = s[0] + 6.0 * glint;
        p[0] = x - w;
        p[2] = x + w;
    }
    for (i, p) in out[1920..1976].chunks_exact_mut(8).enumerate() {
        let span = 5.0 + (i % 3) as f32 * 1.6;
        let i = i as f64;
        let x = wrap(218.0 + i * 27.0 + t * 10.0, 1520.0) - 120.0;
        let y = 213.0 + wave(i * 2.3) * 13.0 - i as f32 * 3.0 + 6.0 * wave(0.34 * t + i * 0.9);
        let tip = y + wave(2.6 * t + i) * 3.5;
        p.copy_from_slice(&[x - span, tip, x, y + 2.0, x, y + 2.0, x + span, tip]);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn movement_preserves_seed_data() {
        for id in 0..4 {
            let mut frame = [0.5; SIZE];
            draw(&mut frame, id, 0.0);
            let start = frame;
            for t in [0.25, 10.0, 86_400.0, 2_592_000.0] {
                draw(&mut frame, id, t);
                assert!(frame.iter().all(|n| n.is_finite()));
                assert_eq!(&frame[SEEDS..], &start[SEEDS..]);
                assert_ne!(&frame[..SEEDS], &start[..SEEDS]);
                if id == 1 {
                    for fish in frame[..56].chunks_exact(7) {
                        assert!((0.0..5.0).contains(&fish[0]));
                        assert!((0.0..10.0).contains(&fish[1]));
                        assert!(fish[5].abs() > 0.0);
                    }
                }
            }
        }
    }
}
