"""The judge itself: good logs pass, and each broken one fails for its own reason. Dot found: only_first, after, back, none_received."""
import os,sys
sys.dont_write_bytecode=True
sys.path.insert(0,sys.argv[1] if len(sys.argv)>1 else os.path.dirname(os.path.abspath(__file__)))
from judge import judge,states
def log(change=None):
  out=[];n=[0]
  def add(who,say):out.append([who,say])
  def put(a,b='null'):n[0]+=1;x=('ERA|%s|null'%a if b=='null' else '%s|%s|ERA'%(b,a))+'|art=true|#%d'%n[0];add('PROBE','PUT '+x);add('HOST','GOT '+x)
  def state(s):add('PROBE','connected=%d engine=%s choice=true line='%(s[0],str(s[1]).lower()))
  def line(s,i):put('≈ %s-%d'%(s,i),'Ana  •  '+s)
  add('HOST','do car');q=states(35);add('PROBE','SONG Mula');put('Ana  •  Mula');[state(s) for s in q[:4]]
  for s in ['S1']+['N%d'%i for i in range(1,21)]:
    if s!='S1':add('PROBE','SONG half');put('ERA')
    add('PROBE','SONG '+s);put('Ana  •  '+s);line(s,0);line(s,1)
  add('PROBE','SONG M1');put('Ana  •  M1');line('M1',0);add('PROBE','SONG other');put('Budi  •  Ana - M1');add('PROBE','SONG S1');put('Ana  •  S1');line('S1',0)
  state(q[4]);put('Ana  •  S1');state(q[5]);line('S1',2);state(q[6]);put('x');state(q[7]);line('S1',3);state(q[8]);put('x');state(q[9]);line('S1',4);state(q[10]);add('HOST','do bye');state(q[11])
  if change:change(out)
  return ['12-29 10:12:29.061  %d  1 I %-8s: %s @%d'%(1 if w=='PROBE' else 2,w,s,1000+10*i) for i,(w,s) in enumerate(out)]
def find(o,s,who=None):return next(i for i,e in enumerate(o) if s in e[1] and who in (None,e[1][:3]))
def got(o,s):return find(o,'|≈ %s|'%s,'GOT')
def number(o): # numbers anew, the same for what is sent and what is received of it
  k=0;was={}
  for e in o:
    if e[1].startswith(('PUT ','GOT ')):
      x,old=e[1].rsplit('#',1)
      if e[1][0]=='P':k+=1;was[old]=k
      e[1]=x+'#%d'%was[old]
def both(o,i,a,b):x='%s|%s|ERA|art=true|#new'%(b,a);o[i:i]=[['PROBE','PUT '+x],['HOST','GOT '+x]];number(o)
def without(o,f):o[:]=[e for e in o if not f(e[1])];number(o)
def only_first(o):without(o,lambda s:'|≈ N' in s)
def after(o):both(o,find(o,'SONG N20')+3,'≈ S1-0','Ana  •  S1')
def in_half(o):both(o,find(o,'SONG N4'),'≈ N3-1','ERA')
def same_name(o):both(o,find(o,'SONG N5')+1,'≈ N4-1','Ana  •  N5')
def before_name(o):both(o,find(o,'SONG N5')+1,'≈ N4-1','Ana  •  N4')
def icy_cache(o):both(o,find(o,'SONG other')+1,'≈ M1-0','Budi  •  Ana - M1')
def no_name(o): # what the owner saw: the station stands above the line, the song nowhere
  for e in o:e[1]=e[1].replace('Ana  •  N7|≈ N7-1|ERA','ERA|≈ N7-1|Ana  •  N7')
def pause_after(o):both(o,find(o,'SONG N5')+1,'♪','Ana  •  N4')
def lost(o):del o[got(o,'N7-1')]
def twice(o):i=got(o,'N7-1');o.insert(i+1,o[i][:])
def invented(o):i=got(o,'N7-1');o[i][1]=o[i][1].replace('N7-1','N7-5')
def swap(o,keep): # what the receiver gets of three in a row: keep names them by place
  i=find(o,'SONG N7');at=[k for k in range(i,i+9) if o[k][1].startswith('GOT ')][:3];x=[o[k][1] for k in at];end=at[2]
  for k in reversed(at):del o[k]
  o[end-2:end-2]=[['HOST',x[k]] for k in keep]
def newer(o):swap(o,(2,2,2))
def newer_once(o):swap(o,(1,1,2))
def back(o):swap(o,(2,1,2))
def older(o):swap(o,(0,1,0))
def none_received(o): # both lines of N7 are sent, and only something newer without a line comes
  i=got(o,'N7-0');j=got(o,'N7-1');k=find(o[j:],'GOT ')+j;k=next(x for x in range(j+1,len(o)) if o[x][1].startswith('GOT '));x=o[k][1]
  o[k+1:k+1]=[['HOST',x],['HOST',x]];del o[j];del o[i]
def one_missing(o):without(o,lambda s:'N9-' in s)
def nothing_sent(o):i=find(o,'SONG N6');del o[i+1:i+7];number(o)
def no_cover(o):
  for e in o:
    if 'N8-1' in e[1]:e[1]=e[1].replace('art=true','art=false')
def end_lost(o):i=max(k for k,e in enumerate(o) if e[1].startswith('GOT '));del o[i];j=max(k for k,e in enumerate(o) if e[1].startswith('PUT '));o[j+1:j+1]=[['PROBE','wait']]*30
def state(o,n):return [k for k,e in enumerate(o) if e[1].startswith('connected=')][n]
def car(o):e=o[state(o,1)];e[1]=e[1].replace('=0 engine=false','=2 engine=true')
def off(o):i=state(o,5);del o[i-2:i];number(o)
def main():
  bad,text=judge(log());assert not bad,bad;print('PASS a good log:',text)
  for f in newer,newer_once:bad,text=judge(log(f));assert not [b for b in bad if 'N7: no line of its own received' not in b],(f.__name__,bad);print('PASS right on',f.__name__+': never back')
  for f,why in [(only_first,'N1: no line of its own sent'),(after,'N20: sent'),(in_half,'half: sent'),(same_name,'N5: sent'),(before_name,'N5: sent'),(icy_cache,'other: sent'),(no_name,'N7: sent ERA|≈ N7-1'),(pause_after,'N5: sent'),(lost,'received'),(twice,'received'),(invented,'not sent like that'),(back,'back to an older'),(older,'back to an older'),(none_received,'N7: no line of its own received'),(one_missing,'N9: no line of its own sent'),(nothing_sent,'sent nothing'),(no_cover,'no cover'),(end_lost,'never received'),(car,'states'),(off,'engine off')]:
    bad,_=judge(log(f));hit=[b for b in bad if why in b];assert hit,(f.__name__,bad);print('PASS fails on',f.__name__+':',hit[0][:110])
main()
