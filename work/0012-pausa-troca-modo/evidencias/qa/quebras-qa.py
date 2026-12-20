import subprocess, os, sys, glob, xml.etree.ElementTree as ET
P = "C:/Users/giorg/Projetos/Tribuna"
OUT = P + "/work/0012-pausa-troca-modo/evidencias/qa/quebras"
os.makedirs(OUT, exist_ok=True)
env = dict(os.environ, JAVA_HOME=f"{P}/.tools/jdk/jdk-21.0.6+7", ANDROID_HOME=f"{P}/.tools/android-sdk", GRADLE_USER_HOME=f"{P}/.tools/gradle_home")
SM = "app/src/main/kotlin/io/github/gigioderico/tribuna/viewmodel/ReadingStateMachine.kt"
VM = "app/src/main/kotlin/io/github/gigioderico/tribuna/viewmodel/PrompterViewModel.kt"
BR = {
 "Q1": (SM, "                                listOf(SideEffect.StopCapture)\n                            } else {\n                                listOf(SideEffect.ResetPosition(event.cursor), SideEffect.StartCapture)",
              "                                emptyList()\n                            } else {\n                                listOf(SideEffect.ResetPosition(event.cursor), SideEffect.StartCapture)"),
 "Q2": (SM, "TransitionResult(ReadingPhase.Idle, currentMode, listOf(SideEffect.EndSession, SideEffect.StopCapture))",
              "TransitionResult(ReadingPhase.Idle, currentMode, if (currentMode == ScrollMode.Constant) listOf(SideEffect.EndSession) else listOf(SideEffect.EndSession, SideEffect.StopCapture))"),
 "Q3": (SM, "listOf(SideEffect.ResetPosition(event.cursor), SideEffect.StartCapture)", "listOf(SideEffect.StartCapture, SideEffect.ResetPosition(event.cursor))"),
 "Q4": (VM, "                    if (speechEngine.state.value == EngineState.Ready) {\n                        speechEngine.startCapture()\n                        _uiState.update { it.copy(micAvailable",
              "                    if (true) {\n                        speechEngine.startCapture()\n                        _uiState.update { it.copy(micAvailable"),
 "Q5": (SM, "                        TransitionResult(currentPhase, event.newMode, emptyList())\n                    }\n\n                    currentPhase is ReadingPhase.Paused",
              "                        TransitionResult(currentPhase, event.newMode, if (event.newMode == ScrollMode.Voice) listOf(SideEffect.StartCapture) else emptyList())\n                    }\n\n                    currentPhase is ReadingPhase.Paused"),
 "Q6": (VM, "is SpeechEvent.Partial -> {\n                if (event.session != activeSessionId) return\n", "is SpeechEvent.Partial -> {\n"),
}
sel = sys.argv[1:] or list(BR)
for name in sel:
    f, a, b = BR[name]
    path = f"{P}/{f}"
    orig = open(path, "rb").read()
    a_, b_ = a.encode(), b.encode()
    if b"\r\n" in orig:
        a_, b_ = a_.replace(b"\n", b"\r\n"), b_.replace(b"\n", b"\r\n")
    assert orig.count(a_) == 1, (name, orig.count(a_))
    for x in glob.glob(f"{P}/app/build/test-results/testDebugUnitTest/*.xml"): os.remove(x)
    open(path, "wb").write(orig.replace(a_, b_))
    try:
        r = subprocess.run([f"{P}/gradlew.bat".replace("/", "\\"), "--offline", ":app:testDebugUnitTest", "--continue", "-q", "--console=plain"], cwd=P, env=env, capture_output=True, text=True, encoding="utf-8", errors="replace")
        txt = r.stdout + r.stderr
        open(f"{OUT}/{name}.txt", "w", encoding="utf-8").write(txt)
        fails=[]; tot=0
        for x in glob.glob(f"{P}/app/build/test-results/testDebugUnitTest/*.xml"):
            for tc in ET.parse(x).getroot().iter("testcase"):
                tot+=1
                if tc.find("failure") is not None or tc.find("error") is not None: fails.append(tc.get("classname").split(".")[-1]+"."+tc.get("name"))
        line = f"{name} rc={r.returncode} testes={tot} falhas={len(fails)}"
        print(line, flush=True)
        for x in fails: print("   ", x)
        if r.returncode != 0 and not fails: print("   SEM XML:", txt[-500:])
    finally:
        open(path, "wb").write(orig)
