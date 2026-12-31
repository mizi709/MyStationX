"""The judge itself: good logs pass, and each broken one fails for its own reason. Dot found: only_first, after, back,
none_received, other_artist, note_other_artist, note_for_words, note_to_note, note_at_the_end."""
import os,sys
sys.dont_write_bytecode=True
sys.path.insert(0,sys.argv[1] if len(sys.argv)>1 else os.path.dirname(os.path.abspath(__file__)))
import re
from judge import judge,killed,states,words,after as coming,NOTED
def log(change=None,late=None):
  out=[];n=[0];on=[0,'',''] # when the song began, its name, its key
  def add(who,say,t):out.append([who,say,t])
  def put(t,text):n[0]+=1;x='%s|art=true|#%d'%(text,n[0]);add('PROBE','PUT '+x,t);add('HOST','GOT '+x,t+20)
  def state(s,t):add('PROBE','connected=%d engine=%s choice=true line='%(s[0],str(s[1]).lower()),t)
  def song(t,key,name):add('PROBE','SONG %s|%s'%(key,name),t);on[:]=[t,name,key];plain(t+50)
  def plain(t):put(t,'ERA|%s|null'%on[1])
  def lines(first,to): # from line first until to, both counted from the start of the song
    i=first
    while max(i*2000,first*2000)+500<to:put(on[0]+i*2000+500,'%s|%s|ERA'%(on[1],'≈ %s-%d'%(on[2],i) if words(i) else '♪'));i+=1
  T=1000;q=states(35);add('HOST','do car',T);song(T+100,'Mula','Ana  •  Mula');[state(s,T+200+i) for i,s in enumerate(q[:4])];T+=1000
  for s in NOTED:
    if s!='S1':song(T,'half','');T+=2500
    song(T,s,'Ana  •  '+s);lines(0,11400);T+=11400
  song(T,'M1','Ana  •  M1');lines(0,9000);T+=9000;song(T,'other','Budi  •  Ana - M1');put(T+500,'Budi  •  Ana - M1|Maaf|ERA');T+=5000
  song(T,'M2','Ana  •  M2');lines(0,7000);T+=7000;song(T,'L1','Ana  •  L1');T+=3000;song(T,'L2','Ana  •  L2');lines(3,9000);T+=9000
  song(T,'S1','Ana  •  S1');lines(0,3000);state(q[4],T+3000);plain(T+3100);state(q[5],T+3200);put(T+4500,'Ana  •  S1|≈ S1-2|ERA');state(q[6],T+4600);plain(T+4700);state(q[7],T+4800)
  put(T+6500,'Ana  •  S1|≈ S1-3|ERA');state(q[8],T+6600);plain(T+6700);state(q[9],T+6800);put(T+8500,'Ana  •  S1|♪|ERA');state(q[10],T+8600);add('HOST','do bye',T+9000);state(q[11],T+9100)
  if change:change(out)
  out.sort(key=lambda e:e[2]);number(out);follow(out);late and late(out)
  return ['12-29 10:12:29.061  %d  1 I %-8s: %s @%d'%(1 if w=='PROBE' else 2,w,s,t) for w,s,t in out]
def follow(o): # every line and note with the three lines that come after it, the same for what is sent and received
  song='';t0=0;was={}
  for e in o:
    if e[1].startswith('SONG '):song=e[1][5:].split('|')[0];t0=e[2]
    if e[1][:4] not in('PUT ','GOT '):continue
    x=e[1][4:]
    if x not in was:
      m=re.search(r'\|≈ (\w+)-(\d+)\|',x)
      was[x]=x.replace(m[0],m[0][:-1]+''.join(' / '+l for l in coming(m[1],int(m[2])))+'|') if m else x.replace('|♪|','|♪'+''.join(' / '+l for l in coming(song,(e[2]-t0)//2000))+'|')
    e[1]=e[1][:4]+was[x]
def number(o): # numbers anew, the same for what is sent and what is received of it
  k=0;was={}
  for e in o:
    if e[1].startswith('PUT '):x,old=e[1].rsplit('#',1);k+=1;was[old]=k;e[1]=x+'#%d'%k
  for e in o:
    if e[1].startswith('GOT ') and '#as-is-' not in e[1]:x,old=e[1].rsplit('#',1);e[1]=x+'#%d'%was[old]
    e[1]=e[1].replace('#as-is-','#')
def find(o,s,who=''):return next(e for e in o if s in e[1] and e[1].startswith(who))
def got(o,s):return find(o,'|≈ %s|'%s,'GOT')
def both(o,t,text):x='%s|art=true|#new%d'%(text,t);o+=[['PROBE','PUT '+x,t],['HOST','GOT '+x,t+5]]
def without(o,f):o[:]=[e for e in o if not f(e[1])]
def when(o,s):return find(o,'SONG %s|'%s)[2]
def change(o,a,b):
  assert any(a in e[1] for e in o),a
  for e in o:e[1]=e[1].replace(a,b)
def only_first(o):without(o,lambda s:'|≈ N' in s)
def after(o):both(o,when(o,'N20')+600,'Ana  •  S1|≈ S1-0|ERA')
def in_half(o):both(o,when(o,'N4')-900,'ERA|≈ N3-1|ERA')
def notice_in_half(o):both(o,when(o,'N4')-900,'ERA|Maaf|ERA')
def same_name(o):both(o,when(o,'N5')+600,'Ana  •  N5|≈ N4-0|ERA')
def before_name(o):both(o,when(o,'N5')+600,'Ana  •  N4|≈ N4-0|ERA')
def icy_cache(o):both(o,when(o,'other')+600,'Budi  •  Ana - M1|≈ M1-0|ERA')
def no_name(o):change(o,'Ana  •  N7|≈ N7-1|ERA','ERA|≈ N7-1|Ana  •  N7') # what the owner saw
def other_artist(o):change(o,'Ana  •  N7|≈','Budi  •  N7|≈')
def merged_name(o):change(o,'Ana  •  M2|≈','Budi  •  Ana - M2|≈') # CAR-18
def notice_name(o):change(o,'Budi  •  Ana - M1|Maaf','Ana  •  M1|Maaf')
def note_other_artist(o):change(o,'Ana  •  N7|♪','Budi  •  N7|♪')
def note_after(o):both(o,when(o,'N5')+100,'Ana  •  N4|♪|ERA')
def note_for_words(o):change(o,'≈ N7-1|','♪|')
def words_for_note(o): # the line before stays where nothing is sung
  t=when(o,'N7');o[:]=[e for e in o if not('♪' in e[1] and t<e[2]<t+11000)]
def note_to_note(o): # a second note must not cover up that the first stayed
  t=when(o,'M2');o[:]=[e for e in o if not(t+8900<e[2])];o+=[['PROBE','SONG N1|Ana  •  N1',t+9000]]
  for i in list(range(5))+[9]:both(o,t+9000+i*2000+500,'Ana  •  N1|%s|ERA'%('♪' if i%5==4 else '≈ N1-%d'%i))
def note_at_the_end(o):
  note_to_note(o);t=when(o,'M2');o[:]=[e for e in o if e[2]<t+9000+18000];o+=[['PROBE','connected=2 engine=true choice=true line=♪',t+9000+21000]]
def too_early(o):change(o,'≈ N7-1|','≈ N7-3|')
def too_late(o):change(o,'≈ N7-3|','≈ N7-1|')
def no_note_received(o):
  t=when(o,'N7');e=next(e for e in o if e[1].startswith('GOT ') and '♪' in e[1] and e[2]>t);y=next(x for x in o if x[1].startswith('GOT ') and x[2]>e[2]);o.remove(e);o.append([y[0],y[1],y[2]+1])
def late_answer(o):both(o,when(o,'L2')+3500,'Ana  •  L2|≈ L1-3|ERA')
def lost(o):o.remove(got(o,'N7-1'))
def twice(o):e=got(o,'N7-1');o.append([e[0],e[1],e[2]+1])
def invented(o):e=got(o,'N7-1');e[1]=e[1].replace('N7-1','N7-0')
def swap(o,keep): # what the receiver gets of the lines 0 to 2 of N7: keep names them by place
  at=[got(o,'N7-%d'%i) for i in range(3)];x=[e[1] for e in at];end=at[2][2]
  for i,e in enumerate(at):e[1]=x[keep[i]];e[2]=end+i
def newer(o):swap(o,(2,2,2))
def newer_once(o):swap(o,(1,1,2))
def back(o):swap(o,(2,1,2))
def older(o):swap(o,(0,1,0))
def none_received(o): # the lines of N7 are sent, and only something newer without a line comes
  t=when(o,'N7');y=next(e for e in o if e[1].startswith('GOT ERA') and e[2]>t+11000)
  for e in o:
    if e[1].startswith('GOT ') and 'N7-' in e[1]:e[1]=y[1];e[2]=y[2]+1
  for e in o:
    if e[1].startswith('GOT ') and '♪' in e[1] and t<e[2]<t+11000:e[1]=y[1];e[2]=y[2]+1
def one_missing(o):without(o,lambda s:'N9-' in s)
def nothing_sent(o):t=when(o,'N6');o[:]=[e for e in o if not(e[1][:4] in('PUT ','GOT ') and t<=e[2]<t+11400)]
def no_cover(o):
  for e in o:
    if 'N8-1' in e[1]:e[1]=e[1].replace('art=true','art=false')
def end_lost(o):e=max((e for e in o if e[1].startswith('GOT ')),key=lambda e:e[2]);o.remove(e)
def state(o,n):return [e for e in o if e[1].startswith('connected=')][n]
def car(o):e=state(o,1);e[1]=e[1].replace('=0 engine=false','=2 engine=true')
def off(o):t=state(o,5)[2];o[:]=[e for e in o if not(e[1][:4] in('PUT ','GOT ') and t-150<e[2]<t)]
def alone(o):change(o,'≈ N7-1 / N7-2 / N7-3 / N7-5|','≈ N7-1|')
def skipped(o):change(o,'≈ N7-1 / N7-2 / N7-3 / N7-5|','≈ N7-1 / N7-3 / N7-5 / N7-6|')
def strange(o):change(o,'≈ N7-1 / N7-2 /','≈ N7-1 / N6-2 /')
def below(o):both(o,when(o,'N5')+600,'ERA|Ana  •  N5 / N4-3 / N4-5|null')
def note_alone(o):change(o,'♪ / N7-5 / N7-6 / N7-7|','♪|')
def main():
  bad,text=judge(log());assert not bad,bad;print('PASS a good log:',text)
  for f in newer,newer_once:bad,text=judge(log(f));assert not bad,(f.__name__,bad);print('PASS right on',f.__name__+': never back')
  for f,why in [(only_first,'N1: no line of its own sent'),(after,'N20: sent'),(in_half,'half: sent'),(notice_in_half,'half: sent'),(same_name,'N5: sent'),(before_name,'N5: sent'),(icy_cache,'other: sent'),(no_name,'N7: sent ERA|≈ N7-1'),
    (other_artist,'N7: sent Budi'),(merged_name,'M2: sent Budi'),(notice_name,'other: sent Ana'),(note_other_artist,'N7: sent Budi'),(note_after,'N5: sent'),(note_for_words,'N7: a note at'),(note_to_note,'N1: the note at line 4 stayed until 18500'),(note_at_the_end,'N1: the note at line 4 stayed until 21000'),(words_for_note,'N7: line 3 stayed'),(too_early,'N7: line 3 at'),(too_late,'N7: line 1 at'),(no_note_received,'N7: no note received'),(late_answer,'L2: sent'),
    (lost,'received'),(twice,'received'),(invented,'not sent like that'),(back,'back to an older'),(older,'back to an older'),(none_received,'N7: no line of its own received'),(one_missing,'N9: no line of its own sent'),(nothing_sent,'sent nothing'),(no_cover,'no cover'),(end_lost,'never received'),(car,'states'),(off,'engine off'),(below,'ordinary text')]:
    bad,_=judge(log(f));hit=[b for b in bad if why in b];assert hit,(f.__name__,why,bad[:5]);print('PASS fails on',f.__name__+':',hit[0][:110])
  for f in alone,skipped,strange,note_alone:
    bad,_=judge(log(late=f));assert [b for b in bad if 'N7: other lines to come' in b],(f.__name__,bad[:5]);print('PASS fails on',f.__name__)
  a='Ana  •  S1|≈ S1-3|ERA|art=true|#9';good=[(1,'PROBE','PUT '+a),(2,'HOST','GOT '+a),(2,'HOST','KILL'),(2,'HOST','DEAD'),(2,'HOST','connected'),(3,'PROBE','prefs'),(2,'HOST','HOLDS nothing')]
  def end(x):return killed(['12-29 10:12:29.061  %d  1 I %-8s: %s @%d'%(p,w,s,i) for i,(p,w,s) in enumerate(x)])[0]
  assert not end(good),end(good);print('PASS a good end')
  late=[(1,'PROBE','PUT '+a),(2,'HOST','GOT '+a)] # the signal takes a second: before the car hears of the end that is the app alive, after it an old line
  assert not end(good[:3]+late+good[3:]);print('PASS a line on its way while the signal is')
  for x in (good[:4]+late+good[4:],good[:4]+late[1:]+good[4:]):assert [b for b in end(x) if 'after the end' in b];print('PASS fails on an end where: a line comes right after it')
  for x,why in [(good[:3]+good[4:],'not told'),(good[:4]+good[5:],'no new session'),(good[:6],'nobody looked'),(good[:6]+[(2,'HOST','HOLDS '+a)],'after the end'),(good[:6]+[(2,'HOST','HOLDS ERA|Ana / S1-4|null|art=true|#9')],'after the end'),(good[:1]+[(1,'PROBE','PUT '+a.replace('#9','#8'))]+good[1:3]+[(2,'HOST','GOT '+a.replace('#9','#8'))]+good[3:],'an older one'),(good[:3]+[(2,'HOST','GOT Ana  •  S1|≈ S1-5|ERA|art=true|#77')]+good[3:],'never sent'),(good[:5]+[(2,'HOST','GOT '+a)]+good[5:],'after the end'),([(1,'PROBE','PUT ERA|Ana|null|art=true|#9'),(2,'HOST','GOT ERA|Ana|null|art=true|#9')]+good[2:],'no line was up'),(good[:5]+[(1,'PROBE','prefs')]+good[6:],'same process')]:
    assert [b for b in end(x) if why in b],(why,end(x));print('PASS fails on an end where:',why)
main()
