param($src,$out)
Add-Type -AssemblyName System.Speech
$f=New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000,[System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen,[System.Speech.AudioFormat.AudioChannel]::Mono)
foreach($n in '01','02','03','04','05','06','07','08','09','10'){
 $s=New-Object System.Speech.Synthesis.SpeechSynthesizer
 $s.SelectVoice('Microsoft Maria Desktop'); $s.Rate=0
 $s.SetOutputToWaveFile("$out\T$n.wav",$f)
 $s.Speak([IO.File]::ReadAllText("$src\T$n.txt",[Text.Encoding]::UTF8)); $s.Dispose()
}
