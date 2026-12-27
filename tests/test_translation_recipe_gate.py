"""The translation workflow and CI both report release APK size without a limit."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]
PAGE = ROOT / "docs/workflows/translation.md"
CI = ROOT / ".github/workflows/ci.yml"

STAT_LINE = re.compile(r"size=\$\(stat -c %s ([^)\s]+)\)")
JOB_HEAD = re.compile(r"^  ([a-z][a-z0-9-]*):\s*$", re.M)


def job_block(ci_text, name):
    """The lines of one job in ci.yml, so a condition on that job can be read."""
    head = None
    for m in JOB_HEAD.finditer(ci_text):
        if head is not None:
            return ci_text[head:m.start()]
        if m.group(1) == name:
            head = m.start()
    return ci_text[head:] if head is not None else ""


def runs_on_pull_requests(ci_text):
    """False when the launcher job carries an `if:` that would keep it off a pull request."""
    block = job_block(ci_text, "launcher")
    if not block:
        raise AssertionError("ci.yml has no `launcher:` job, so the size report cannot run")
    for line in block.splitlines():
        if re.match(r"^    if:", line):
            return "pull_request" in line
    return True


def steps(text):
    """[(number, text)] for the recipe's numbered steps, wrapped lines joined; prose is not a step."""
    out = []
    for line in text.splitlines():
        m = re.match(r"^(\d+)\.\s+(.*)$", line)
        if m:
            out.append([int(m.group(1)), m.group(2).strip()])
        elif not line.strip():
            continue
        elif line.startswith((" ", "\t")) and out:
            out[-1][1] += " " + line.strip()
        else:
            out.append([0, line.strip()])  # a paragraph: kept out of the steps below
    return [(n, t) for n, t in out if n]


class TranslationSizeReportTest(unittest.TestCase):
    def test_ci_reports_size_without_a_threshold(self):
        ci = CI.read_text(encoding="utf-8")
        self.assertTrue(runs_on_pull_requests(ci))
        job = job_block(ci, "launcher")
        self.assertIn('echo "Release APK is $size bytes', job)
        self.assertNotRegex(job, r'\$size"?\s+-(lt|le|ge|gt)')

    def test_recipe_measures_the_same_apk_as_ci(self):
        job = job_block(CI.read_text(encoding="utf-8"), "launcher")
        apk = STAT_LINE.search(job).group(1)
        self.assertEqual("launcher/app/build/outputs/apk/release/app-release.apk", apk)
        matching = [t for _, t in steps(PAGE.read_text(encoding="utf-8")) if apk in t]
        self.assertEqual(1, len(matching))
        for detail in ("stat -c %s", "stat -f %z", "without a fixed limit"):
            self.assertIn(detail, matching[0])

    def test_the_recipe_keeps_its_numbering(self):
        read = steps(PAGE.read_text(encoding="utf-8"))
        self.assertGreaterEqual(len(read), 8, "read too few steps to prove anything")
        self.assertEqual(list(range(1, len(read) + 1)), [n for n, _ in read],
                         "the recipe's steps are not numbered 1..N, so a renumbering lost a step")


class TranslationRecipeReaderTest(unittest.TestCase):
    def test_a_wrapped_step_is_joined(self):
        self.assertEqual([(1, "Check the APK size.")], steps("1. Check the APK\n   size."))

    def test_a_page_without_steps_reads_as_none(self):
        self.assertEqual([], steps("No numbered steps here.\n\n- a bullet\n"))

    def test_a_main_only_report_is_detected(self):
        push_only = "jobs:\n  launcher:\n    if: github.event_name == 'push'\n"
        self.assertFalse(runs_on_pull_requests(push_only))


if __name__ == "__main__":
    unittest.main()
