"""The judge itself: a good log passes, and each broken one fails for its own reason. The first two broken ones are Dot's."""
import sys
sys.path.insert(0,sys.argv[1] if len(sys.argv)>1 else __file__.rsplit('/',1)[0])
from judge import judge,states
def log(change=None):
  out=[];t=[1000]
  def add(who,say,pid=None):t[0]+=10;out.append([who,say,pid or {'PROBE':1,'HOST':2}[who],t[0]])
  def got(a,b='null'):add('HOST','GOT ERA|%s|%s|art=true'%(a,b))
  def state(s):add('PROBE','connected=%d engine=%s choice=true line='%(s[0],str(s[1]).lower()))
  def line(n,i):add('PROBE','PUT %s-%d'%(n,i));got('≈ %s-%d'%(n,i),'Ana  •  '+n)
  add('HOST','do car');q=states(35);add('PROBE','SONG Mula');got('Ana  •  Mula');[state(s) for s in q[:4]]
  for n in ['S1']+['N%d'%i for i in range(1,21)]:
    if n!='S1':add('PROBE','SONG half');got('ERA')
    add('PROBE','SONG '+n);got('Ana  •  '+n);line(n,0);line(n,1)
  state(q[4]);got('Ana  •  N20');state(q[5]);line('N20',2);state(q[6]);got('x');state(q[7]);line('N20',3);state(q[8]);got('x');state(q[9]);line('N20',4);state(q[10]);add('HOST','do bye');state(q[11])
  if change:change(out)
  return ['12-29 10:12:29.061  %d  %d I %-8s: %s @%d'%(p,p,w,s,x) for w,s,p,x in out]
def find(o,s):return next(i for i,e in enumerate(o) if e[1]==s)
def only_first(o):o[:]=[e for e in o if not('N' in e[1] and ('PUT ' in e[1] or 'GOT ERA|≈' in e[1]))]
def after(o):i=find(o,'SONG N20');o.insert(i+2,['HOST','GOT ERA|≈ S1-0|Ana  •  S1|art=true',2,o[i+1][3]+1])
def in_half(o):i=find(o,'PUT N3-1');j=next(k for k in range(i,len(o)) if o[k][1]=='SONG half');o.insert(j+2,['HOST','GOT ERA|≈ N3-1|null|art=true',2,o[j+1][3]+1])
def same_name(o):i=find(o,'SONG N5');o.insert(i+2,['HOST','GOT ERA|≈ N4-1|Ana  •  N5|art=true',2,o[i+1][3]+1])
def lost(o):del o[find(o,'GOT ERA|≈ N7-1|Ana  •  N7|art=true')]
def twice(o):i=find(o,'GOT ERA|≈ N7-1|Ana  •  N7|art=true');o.insert(i+1,o[i])
def one_missing(o):o[:]=[e for e in o if 'N9-' not in e[1]]
def late(o):
  i=find(o,'SONG N6')
  for e in o[i+1:]:e[3]+=1500
def not_cleared(o):i=find(o,'SONG N6');del o[i+1]
def car(o):i=[k for k,e in enumerate(o) if e[1].startswith('connected=')][1];o[i][1]=o[i][1].replace('=0 engine=false','=2 engine=true')
def off(o):i=[k for k,e in enumerate(o) if e[1].startswith('connected=')][5];del o[i-1]
bad,text=judge(log());assert not bad,bad;print('PASS a good log:',text)
for f,why in [(only_first,'never showed'),(after,'N20: S1-0'),(in_half,'half: N3-1'),(same_name,'N5: N4-1'),(lost,'sent'),(twice,'sent'),(one_missing,'N9 never'),(late,'until the line was gone'),(not_cleared,'N6'),(car,'states'),(off,'engine off')]:
  bad,_=judge(log(f));assert any(why in b for b in bad),(f.__name__,bad);print('PASS fails on',f.__name__+':',bad[0])
