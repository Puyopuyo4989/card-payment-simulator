"""format_and_test.py のテスト（標準ライブラリ unittest のみ）。

実行方法（リポジトリのルートで）:
    python3 -m unittest discover -s .claude/hooks/tests -v

hook を実際に subprocess で起動し、PostToolUse の入力 JSON を stdin に渡して
出力（block の JSON か、無出力か）と、呼ばれたコマンドを確認する。

本物の Maven・Prettier・vitest は動かさない。一時ディレクトリを CLAUDE_PROJECT_DIR にして、
./mvnw と npx を「呼ばれた引数を記録し、FAKE_FAIL_ON を含む呼び出しだけ失敗する」偽物に差し替える。
"""
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

import fake_maven

SCRIPT = Path(__file__).resolve().parent.parent / "format_and_test.py"

FAKE_COMMAND = """#!/bin/sh
echo "$PWD|$*" >> "$FAKE_LOG"
if [ -n "$FAKE_FAIL_ON" ]; then
  case "$*" in
    *"$FAKE_FAIL_ON"*) echo "FAKE FAILURE: $*"; exit 1 ;;
  esac
fi
exit 0
"""

# tools/semgrep/run.sh の偽物。引数の頭に「run.sh」を付けて記録し（Spotless の呼び出しと見分ける）、
# FAKE_FAIL_ON="run.sh" で失敗させられるようにする
FAKE_SEMGREP_RUN = FAKE_COMMAND.replace("$*", "run.sh $*")


class HookTestCase(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.project = Path(tmp.name).resolve()
        self.bin = self.project / "fake-bin"
        self.bin.mkdir()
        (self.project / "frontend").mkdir()
        (self.project / "tools" / "semgrep").mkdir(parents=True)
        self.log = self.project / "calls.log"
        for path in (self.project / "mvnw", self.bin / "npx"):
            path.write_text(FAKE_COMMAND)
            path.chmod(0o755)
        semgrep_run = self.project / "tools" / "semgrep" / "run.sh"
        semgrep_run.write_text(FAKE_SEMGREP_RUN)
        semgrep_run.chmod(0o755)

    def run_hook(self, file_path, tool_name="Edit", fail_on="", extra_env=None, under_build=False):
        payload = json.dumps(
            {
                "hook_event_name": "PostToolUse",
                "tool_name": tool_name,
                "tool_input": {"file_path": file_path},
                "cwd": str(self.project),
            }
        )
        env = {
            **os.environ,
            "CLAUDE_PROJECT_DIR": str(self.project),
            "PATH": f"{self.bin}{os.pathsep}{os.environ.get('PATH', '')}",
            "FAKE_LOG": str(self.log),
            "FAKE_FAIL_ON": fail_on,
            **(extra_env or {}),
        }
        command = [sys.executable, str(SCRIPT)]
        if under_build:
            command = fake_maven.under_build(command)
        return subprocess.run(
            command,
            cwd=self.project,
            input=payload,
            capture_output=True,
            text=True,
            env=env,
            timeout=10,
        )

    def calls(self):
        """偽物のコマンドが呼ばれた記録: [(カレントディレクトリ, 引数), ...]"""
        if not self.log.exists():
            return []
        return [tuple(line.split("|", 1)) for line in self.log.read_text().splitlines()]

    def path(self, rel):
        return str(self.project / rel)

    def assertSilent(self, proc):
        self.assertEqual(proc.returncode, 0, msg=proc.stderr)
        self.assertEqual(proc.stdout.strip(), "", msg=proc.stdout)

    def assertBlockedWith(self, proc, *texts):
        self.assertEqual(proc.returncode, 0, msg=proc.stderr)
        self.assertTrue(proc.stdout.strip(), msg="失敗が Claude に返されなかった")
        out = json.loads(proc.stdout)
        self.assertEqual(out["decision"], "block")
        for text in texts:
            self.assertIn(text, out["reason"])


# ------------------------------------------------------------------ Java


class TestJava(HookTestCase):
    def test_formats_only_that_file_with_spotless_then_checks_money_rule(self):
        for tool in ("Edit", "Write", "MultiEdit"):
            with self.subTest(tool=tool):
                self.log.unlink(missing_ok=True)
                target = self.path("src/main/java/com/example/Foo.java")
                proc = self.run_hook(target, tool_name=tool)
                self.assertSilent(proc)
                self.assertEqual(
                    self.calls(),
                    [
                        (
                            str(self.project),
                            f"--quiet --batch-mode spotless:apply -DspotlessFiles=\\Q{target}\\E",
                        ),
                        (str(self.project), f"run.sh {target}"),
                    ],
                )

    def test_test_sources_are_formatted_but_not_checked_by_money_rule(self):
        # 金額の決まり（Semgrep）の対象はアプリのコードだけ（ADR 0018。スキル①②の grep と同じ）
        proc = self.run_hook(self.path("src/test/java/com/example/FooTest.java"))
        self.assertSilent(proc)
        self.assertEqual(len(self.calls()), 1)
        self.assertIn("spotless:apply", self.calls()[0][1])

    def test_money_rule_violation_is_returned_to_claude(self):
        proc = self.run_hook(self.path("src/main/java/com/example/Foo.java"), fail_on="run.sh")
        self.assertBlockedWith(proc, "Semgrep", "FAKE FAILURE", "Foo.java")

    def test_spotless_failure_stops_before_money_rule(self):
        self.run_hook(self.path("src/main/java/com/example/Foo.java"), fail_on="spotless:apply")
        self.assertEqual([args for _, args in self.calls() if args.startswith("run.sh")], [])

    def test_does_not_run_tests(self):
        self.run_hook(self.path("src/main/java/com/example/Foo.java"))
        for _, args in self.calls():
            self.assertNotIn("test", args.split())
            self.assertNotIn("vitest", args)

    def test_spotless_failure_is_returned_to_claude(self):
        proc = self.run_hook(self.path("src/main/java/com/example/Foo.java"), fail_on="spotless:apply")
        self.assertBlockedWith(proc, "Spotless", "FAKE FAILURE", "Foo.java")


# ------------------------------------------------------------------ フロント


class TestFrontend(HookTestCase):
    def test_prettier_then_eslint_then_vitest_related(self):
        for rel in ("frontend/src/App.tsx", "frontend/src/lib/util.ts"):
            with self.subTest(file=rel):
                self.log.unlink(missing_ok=True)
                frontend_rel = rel.removeprefix("frontend/")
                proc = self.run_hook(self.path(rel))
                self.assertSilent(proc)
                self.assertEqual(
                    self.calls(),
                    [
                        (str(self.project / "frontend"), f"--no-install prettier --write {frontend_rel}"),
                        # 注意（warning）も失敗にする（npm run lint と同じ。ADR 0017）
                        (str(self.project / "frontend"), f"--no-install eslint --max-warnings 0 {frontend_rel}"),
                        (
                            str(self.project / "frontend"),
                            f"--no-install vitest related --run --passWithNoTests {frontend_rel}",
                        ),
                    ],
                )

    def test_test_failure_is_returned_to_claude(self):
        proc = self.run_hook(self.path("frontend/src/App.tsx"), fail_on="vitest")
        self.assertBlockedWith(proc, "vitest related", "FAKE FAILURE", "App.tsx")

    def test_eslint_failure_is_returned_to_claude(self):
        proc = self.run_hook(self.path("frontend/src/App.tsx"), fail_on="eslint")
        self.assertBlockedWith(proc, "ESLint", "FAKE FAILURE", "App.tsx")

    def test_eslint_failure_stops_before_tests(self):
        self.run_hook(self.path("frontend/src/App.tsx"), fail_on="eslint")
        self.assertEqual([args for _, args in self.calls() if "vitest" in args], [])

    def test_prettier_failure_stops_before_eslint_and_tests(self):
        proc = self.run_hook(self.path("frontend/src/App.tsx"), fail_on="prettier")
        self.assertBlockedWith(proc, "Prettier", "FAKE FAILURE")
        self.assertEqual(len(self.calls()), 1)

    def test_long_output_is_truncated(self):
        # 失敗の出力が長すぎても Claude に返す内容は上限までに収める
        (self.bin / "npx").write_text('#!/bin/sh\nyes "long line of test output" | head -n 5000\nexit 1\n')
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        self.assertBlockedWith(proc, "省略")
        self.assertLess(len(json.loads(proc.stdout)["reason"]), 5000)

    def test_color_codes_are_removed(self):
        (self.bin / "npx").write_text("#!/bin/sh\nprintf '\\033[36m<h1 />\\033[39m\\n'\nexit 1\n")
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        self.assertBlockedWith(proc, "<h1 />")
        self.assertNotIn("\x1b", json.loads(proc.stdout)["reason"])

    def test_timeout_is_returned_to_claude(self):
        # 制限を 1 秒に縮め、5 秒待つ偽物の npx がタイムアウトすることを確かめる
        # （exec にして、殺したときに sleep が残って出力のパイプを開いたままにしないようにする）
        (self.bin / "npx").write_text("#!/bin/sh\nexec sleep 5\n")
        proc = self.run_hook(self.path("frontend/src/App.tsx"), extra_env={"FORMAT_AND_TEST_TIMEOUT": "1"})
        self.assertBlockedWith(proc, "Prettier", "1 秒でタイムアウトしました")


class TestTimeoutBudget(unittest.TestCase):
    """コマンド 1 つの制限 × いちばん多いコマンドの数が、settings.json の hook 全体の制限に収まること。"""

    def test_いちばん多いフロントの3つのコマンドが_hook_全体の制限に収まる(self):
        settings = json.loads((SCRIPT.parent.parent / "settings.json").read_text())
        timeouts = [
            hook["timeout"]
            for entry in settings["hooks"]["PostToolUse"]
            for hook in entry["hooks"]
            if "format_and_test.py" in hook["command"]
        ]
        self.assertEqual(len(timeouts), 1)
        # FORMAT_AND_TEST_TIMEOUT を設定していないときの値（25 秒）で数える
        env = {k: v for k, v in os.environ.items() if k != "FORMAT_AND_TEST_TIMEOUT"}
        command_timeout = float(
            subprocess.run(
                [sys.executable, "-c", "import format_and_test; print(format_and_test.COMMAND_TIMEOUT)"],
                cwd=SCRIPT.parent,
                env=env,
                capture_output=True,
                text=True,
                check=True,
            ).stdout
        )
        # フロントは Prettier・ESLint・vitest related の3つ。Python の起動などの分も少し残す
        self.assertLess(command_timeout * 3, timeouts[0])


# ------------------------------------------------------------------ ほかのビルドとの衝突


class TestOtherBuild(HookTestCase):
    """ほかの ./mvnw verify（手で動かしたもの、pre-push、Stop の hook）とぶつからないようにする。"""

    def assertSkippedWith(self, proc, *texts):
        # 飛ばしたことは、止めずに（block にせず）additionalContext で Claude に伝える
        self.assertEqual(proc.returncode, 0, msg=proc.stderr)
        self.assertTrue(proc.stdout.strip(), msg="飛ばした理由が Claude に返されなかった")
        out = json.loads(proc.stdout)
        self.assertNotIn("decision", out)
        self.assertEqual(out["hookSpecificOutput"]["hookEventName"], "PostToolUse")
        for text in texts:
            self.assertIn(text, out["hookSpecificOutput"]["additionalContext"])

    def test_frontend_の変更で_ほかのビルドが動いていたら何も動かさず理由を伝える(self):
        other = fake_maven.start_java_build(self, self.project)
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        self.assertSkippedWith(proc, "ほかの Maven のビルド", str(other.pid), "App.tsx")
        self.assertEqual(self.calls(), [])

    def test_飛ばしたときは_フォーマットを直していないことと_Stop_も飛ばしうることを伝える(self):
        fake_maven.start_java_build(self, self.project)
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        # verify はフォーマットを確かめるだけで直さない。Stop の時点でまだビルドが動いていれば Stop も飛ばす
        self.assertSkippedWith(proc, "Spotless・Prettier では直していません", "Stop の hook も飛ばします")

    def test_フロントの変更で飛ばしたときは_ESLint_も動かしていないことを伝える(self):
        # ESLint は node_modules を読むので、verify が部品を入れ直している途中だとぶつかる。Stop の verify で動く
        fake_maven.start_java_build(self, self.project)
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        self.assertSkippedWith(proc, "フォーマット・ESLint・テストを今回は飛ばしました")
        self.assertEqual(self.calls(), [])

    def test_動かし続けている_spring_boot_run_は数えない(self):
        fake_maven.start_java_run(self, self.project)
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        self.assertSilent(proc)
        self.assertEqual(len(self.calls()), 3)

    def test_アプリのコードの変更で_ほかのビルドが動いていたら_金額の決まりだけ確かめて理由を伝える(self):
        # Semgrep は target/ や node_modules を使わないので、ほかのビルドとぶつからない。
        # Stop の hook の verify は Semgrep を動かさないので、ここで飛ばすと CI まで気づけない（ADR 0018）
        other = fake_maven.start_mvnw_build(self, self.project)
        target = self.path("src/main/java/com/example/Foo.java")
        proc = self.run_hook(target)
        self.assertSkippedWith(
            proc, "ほかの Maven のビルド", str(other.pid), "Foo.java", "金額の決まり（Semgrep）は確かめました"
        )
        self.assertEqual(self.calls(), [(str(self.project), f"run.sh {target}")])

    def test_ほかのビルドが動いていても_金額の決まりに反していたら_Claude_に返す(self):
        fake_maven.start_mvnw_build(self, self.project)
        proc = self.run_hook(self.path("src/main/java/com/example/Foo.java"), fail_on="run.sh")
        self.assertBlockedWith(proc, "Semgrep", "FAKE FAILURE", "Foo.java", "ほかの Maven のビルド")

    def test_テストのコードの変更で_ほかのビルドが動いていたら何も動かさず理由を伝える(self):
        other = fake_maven.start_mvnw_build(self, self.project)
        proc = self.run_hook(self.path("src/test/java/com/example/FooTest.java"))
        self.assertSkippedWith(proc, "ほかの Maven のビルド", str(other.pid), "FooTest.java")
        self.assertEqual(self.calls(), [])

    def test_対象外のファイルでは_ほかのビルドが動いていても何も言わない(self):
        fake_maven.start_java_build(self, self.project)
        proc = self.run_hook(self.path("README.md"))
        self.assertSilent(proc)

    def test_自分を動かしたビルドはほかのビルドと見間違えない(self):
        proc = self.run_hook(self.path("frontend/src/App.tsx"), under_build=True)
        self.assertSilent(proc)
        self.assertEqual(len(self.calls()), 3)

    def test_別のディレクトリのビルドは数えない(self):
        elsewhere = tempfile.TemporaryDirectory()
        self.addCleanup(elsewhere.cleanup)
        fake_maven.start_java_build(self, elsewhere.name)
        proc = self.run_hook(self.path("frontend/src/App.tsx"))
        self.assertSilent(proc)
        self.assertEqual(len(self.calls()), 3)


# ------------------------------------------------------------------ 対象外


class TestIgnored(HookTestCase):
    def test_other_files_do_nothing(self):
        for rel in [
            "README.md",
            "pom.xml",
            ".claude/settings.json",
            "frontend/package.json",
            "frontend/vite.config.ts",  # frontend/src の外
            "frontend/src/index.css",
            "frontend/src/App.jsx",
            "docs/Example.java",  # src の外
            "frontend/src/Foo.java",
            "src/main/resources/application.properties",
        ]:
            with self.subTest(file=rel):
                proc = self.run_hook(self.path(rel))
                self.assertSilent(proc)
                self.assertEqual(self.calls(), [])

    def test_files_outside_project_do_nothing(self):
        proc = self.run_hook("/tmp/elsewhere/src/Foo.java")
        self.assertSilent(proc)
        self.assertEqual(self.calls(), [])

    def test_missing_file_path_does_nothing(self):
        proc = self.run_hook("")
        self.assertSilent(proc)
        self.assertEqual(self.calls(), [])

    def test_invalid_input_is_reported_without_blocking(self):
        proc = subprocess.run(
            [sys.executable, str(SCRIPT)], input="not json", capture_output=True, text=True, timeout=10
        )
        self.assertEqual(proc.returncode, 1)
        self.assertIn("解析できませんでした", proc.stderr)
        self.assertEqual(proc.stdout.strip(), "")


if __name__ == "__main__":
    unittest.main()
