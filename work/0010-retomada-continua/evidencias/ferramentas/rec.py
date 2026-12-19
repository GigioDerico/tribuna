import sys,wave,json,glob,os,array,random,math
import vosk
vosk.SetLogLevel(-2)
m=vosk.Model(sys.argv[1]); random.seed(1)
for f in sorted(glob.glob('wav/T*.wav')):
    w=wave.open(f); a=array.array('h',w.readframes(w.getnframes())); assert w.getframerate()==16000
    rms=math.sqrt(sum(x*x for x in a)/len(a)); n=os.path.basename(f)[:3]
    for cond,snr in (('limpo',None),('snr15',15),('snr8',8)):
        g=0 if snr is None else rms/10**(snr/20)
        b=a if not g else array.array('h',(max(-32768,min(32767,int(x+random.gauss(0,g)))) for x in a))
        r=vosk.KaldiRecognizer(m,16000); out=[]
        for i in range(0,len(b),3200):
            if r.AcceptWaveform(b[i:i+3200].tobytes()): out.append('F '+json.loads(r.Result())['text'])
            else: out.append('P '+json.loads(r.PartialResult())['partial'])
        out.append('F '+json.loads(r.FinalResult())['text'])
        open(f'ev/{n}-{cond}.txt','w',encoding='utf8',newline='\n').write('\n'.join(out))
        if n in('T01','T02'): print(n,cond,' | '.join(o[2:] for o in out if o[0]=='F')[:500])
