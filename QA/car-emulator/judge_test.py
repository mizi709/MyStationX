"""The judge itself: a good log passes, and each broken one fails for its own reason. The first two broken ones are Dot's."""
import sys
sys.path.insert(0,sys.argv[1] if len(sys.argv)>1 else __file__.rsplit('/',1)[0])
from judge import judge,states
def log(change=None):
  out=[]
  def add(who,say):out.append([who,say])
  def put(a,b='null'):add('PROBE','PUT ERA|%s|%s|art=true'%(a,b));add('HOST','GOT ERA|%s|%s|art=true'%(a,b))
  def state(s):add('PROBE','connected=%d engine=%s choice=true line='%(s[0],str(s[1]).lower()))
  def line(n,i):put('≈ %s-%d'%(n,i),'Ana  •  '+n)
  add('HOST','do car');q=states(35);add('PROBE','SONG Mula');put('Ana  •  Mula');[state(s) for s in q[:4]]
  for n in ['S1']+['N%d'%i for i in range(1,21)]:
    if n!='S1':add('PROBE','SONG half');put('ERA')
    add('PROBE','SONG '+n);put('Ana  •  '+n);line(n,0);line(n,1)
  state(q[4]);put('Ana  •  N20');state(q[5]);line('N20',2);state(q[6]);put('x');state(q[7]);line('N20',3);state(q[8]);put('x');state(q[9]);line('N20',4);state(q[10]);add('HOST','do bye');state(q[11])
  if change:change(out)
  return ['12-29 10:12:29.061  %d  1 I %-8s: %s @%d'%(1 if w=='PROBE' else 2,w,s,1000+10*i) for i,(w,s) in enumerate(out)]
def find(o,s):return next(i for i,e in enumerate(o) if e[1]==s)
def both(o,i,a,b):x='ERA|%s|%s|art=true'%(a,b);o[i:i]=[['PROBE','PUT '+x],['HOST','GOT '+x]]
def only_first(o):o[:]=[e for e in o if '|≈ N' not in e[1]]
def after(o):both(o,find(o,'SONG N20')+3,'≈ S1-0','Ana  •  S1')
def in_half(o):both(o,find(o,'SONG N4')-0,'≈ N3-1','null')
def same_name(o):both(o,find(o,'SONG N5')+1,'≈ N4-1','Ana  •  N5')
def before_name(o):both(o,find(o,'SONG N5')+1,'≈ N4-1','Ana  •  N4')
def lost(o):del o[find(o,'GOT ERA|≈ N7-1|Ana  •  N7|art=true')]
def twice(o):i=find(o,'GOT ERA|≈ N7-1|Ana  •  N7|art=true');o.insert(i+1,o[i])
def order(o):i=find(o,'GOT ERA|≈ N7-0|Ana  •  N7|art=true');j=find(o,'GOT ERA|≈ N7-1|Ana  •  N7|art=true');o[i],o[j]=o[j],o[i]
def older(o):i=find(o,'GOT ERA|≈ N7-1|Ana  •  N7|art=true');o[i][1]='GOT ERA|≈ N7-0|Ana  •  N7|art=true'
def newer(o):i=find(o,'GOT ERA|≈ N7-0|Ana  •  N7|art=true');x=o.pop(i);x[1]='GOT ERA|≈ N7-1|Ana  •  N7|art=true';o.insert(i+1,x)
def one_missing(o):o[:]=[e for e in o if 'N9-' not in e[1]]
def nothing_sent(o):i=find(o,'SONG N6');o[i+1:i+7]=[]
def no_cover(o):o[:]=[[w,s.replace('art=true','art=false') if 'N8-1' in s else s] for w,s in o]
def car(o):i=[k for k,e in enumerate(o) if e[1].startswith('connected=')][1];o[i][1]=o[i][1].replace('=0 engine=false','=2 engine=true')
def off(o):i=[k for k,e in enumerate(o) if e[1].startswith('connected=')][5];del o[i-2:i]
bad,text=judge(log());assert not bad,bad;print('PASS a good log:',text)
bad,text=judge(log(newer));assert not bad and 'instead 1' in text,(bad,text);print('PASS the newer of two at once is right')
for f,why in [(only_first,'never showed'),(after,'N20: ≈ S1-0'),(in_half,'half: ≈ N3-1'),(same_name,'N5: ≈ N4-1'),(before_name,'N5: ≈ N4-1'),(lost,'sent'),(twice,'sent'),(order,'sent'),(older,'received ERA|≈ N7-0'),(one_missing,'N9 never'),(nothing_sent,'sent nothing'),(no_cover,'without the cover'),(car,'states'),(off,'engine off')]:
  bad,_=judge(log(f));assert any(why in b for b in bad),(f.__name__,bad);print('PASS fails on',f.__name__+':',next(b for b in bad if why in b)[:110])
