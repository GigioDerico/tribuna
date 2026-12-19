import subprocess, os, sys, re, shutil
P = "C:/Users/giorg/Projetos/Tribuna"
Q = "C:/Users/giorg/AppData/Local/Temp/claude/s/978868565075/scratchpad/qa"
OUT = "C:/Users/giorg/AppData/Local/Temp/claude/s/978868565075/scratchpad/qa-tools/saidas"
os.makedirs(OUT, exist_ok=True)
env = dict(os.environ, JAVA_HOME=f"{P}/.tools/jdk/jdk-21.0.6+7", ANDROID_HOME=f"{P}/.tools/android-sdk", GRADLE_USER_HOME=f"{P}/.tools/gradle_home")
ALIGN = "core/src/main/kotlin/io/github/gigioderico/tribuna/align/Aligner.kt"
VM = "app/src/main/kotlin/io/github/gigioderico/tribuna/viewmodel/PrompterViewModel.kt"
CORE = [":core:test", "--tests", "*AlignerRetomadaTest", "--tests", "*AlignerBoundaryTest", "--tests", "*AlignerTrajectoryTest", "--tests", "*ReproducaoVoskTest"]
APP = [":app:testDebugUnitTest", "--tests", "*PrompterInicioEFimTest", "--tests", "*ReadingStateMachineTest"]
BR = {
 "BASE-core": (ALIGN, None, None, CORE),
 "BASE-app": (VM, None, None, APP),
 "C1": (ALIGN, "state.cursor + params.window, tokens.lastIndex", "state.cursor + params.window + 1, tokens.lastIndex", CORE),
 "C5": (ALIGN, "val distant = ahead.filter(::isStrong).singleOrNull()", "val distant = ahead.filter(::isStrong).firstOrNull()", CORE),
 "V3": (VM, "        aligner = Aligner(tokens, params)\n    }", "        aligner = Aligner(tokens, params)\n        alignState = AlignState(0, 0, 0, Move.Stay, 0.0)\n    }", APP),
 "V6": (VM, "request == startRequest && speechEngine", "speechEngine", APP),
 "V7": (VM, "FINISH_DELAY_MS = 2_000L", "FINISH_DELAY_MS = 1_999L", APP),
 "V9": (VM, "} else if (finishJob == null) {", "} else {\n            finishJob?.cancel()", APP),
 "V10": (VM, "        if (!atEnd) {\n            finishJob?.cancel()\n            finishJob = null\n", "        if (!atEnd) {\n", APP),
}
sel = sys.argv[1:] or list(BR)
for name in sel:
    f, a, b, cmd = BR[name]
    path = f"{Q}/{f}"
    orig = open(path, encoding="utf-8", newline="").read()
    if a:
        assert orig.count(a) == 1, (name, orig.count(a))
        open(path, "w", encoding="utf-8", newline="").write(orig.replace(a, b))
    try:
        r = subprocess.run([Q.replace("/", "\\") + "\\gradlew.bat", "--offline", *cmd, "--rerun-tasks" if False else "--no-daemon" if False else "-q", "--console=plain"], cwd=Q, env=env, capture_output=True, text=True, encoding="utf-8", errors="replace")
        txt = r.stdout + r.stderr
        open(f"{OUT}/{name}.txt", "w", encoding="utf-8").write(txt)
        import glob, xml.etree.ElementTree as ET
        fails=[]; tot=0
        d = "app/build/test-results/testDebugUnitTest" if cmd is APP else "core/build/test-results/test"
        for x in glob.glob(f"{Q}/{d}/*.xml"):
            for tc in ET.parse(x).getroot().iter("testcase"):
                tot+=1
                if tc.find("failure") is not None or tc.find("error") is not None: fails.append(tc.get("name"))
        print(name, "rc", r.returncode, "testes", tot, "falhas", len(fails))
        for x in fails: print("   ", x)
        if r.returncode != 0 and not fails: print("   ", txt[-600:])
    finally:
        open(path, "w", encoding="utf-8", newline="").write(orig)
