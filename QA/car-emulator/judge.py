"""Follows the log in time. Every metadata has a number, and every song says its full name and when it began. What the app sent
is held against that, and what the other process received against the numbers.

Fails when a line or a note is sent for another song, below another name than the full one of its song, or while only half a
name is known; when what follows a line or a note is not the next three lines of the song; when a line comes at the wrong time or stays too long, above all where the lyrics have nothing to sing; when a
note stands where there are words; when a change sends nothing; when a song has no line of its own, or no note, among those
sent or among those received (a note never counts as a line); when something is received that was not sent like that, or an
older one after a newer; when one is missing with nothing newer in its place, or the last one never comes; when a line comes
without the cover; or when a step of run.sh ends in another state than it should.
Received is not seen: what a head unit shows is for a car or Google's Desktop Head Unit to say."""
import re,sys
NOTED=['S1']+['N%d'%i for i in range(1,21)]
SONGS=NOTED+['M1','M2','L2']                 # L1 is over before its lyrics come
CUE,REST=2000,1500                           # Probe.java: a line every two seconds; LyricCar.java: how long one stays at least
EARLY,LATE=300,1200                          # the clock of the probe goes in steps, and an emulator is slow
LINES=90                                     # Probe.java: so many in a song
def words(i):return i%5!=4                   # Probe.java: every fifth line has none
def states(sdk):
  off,on=(0,False),(2,True)
  return [off,off,on,on,on,(2,False) if sdk>=28 else on,on,off,on,off,on,on]
def line(text):
  """(song, number) of a line, ('♪', None) of a note, ('', None) of a notice, None when the app shows no lyrics."""
  name,artist,album=text.split('|')[:3];artist=artist.split(' / ')[0]
  k=re.fullmatch(r'(?:≈ )?(\w+)-(\d+)',artist)
  return (k[1],int(k[2])) if k else ('♪',None) if artist=='♪' else ('',None) if album=='ERA' else None
def stray(text): # a line of a song anywhere but in the first row, where line() finds it
  x=text.split('|');return any(re.fullmatch(r'(?:≈ )?\w+-\d+',r) for f in x[:3] for r in f.split(' / '))
def after(song,i):return ['%s-%d'%(song,j) for j in range(i+1,LINES) if words(j)][:3] # LyricCar.java: three more to come
def judge(log,sdk=35,songs=SONGS,noted=NOTED,want=None):
  bad=[];sent={};got=[];put={};come={};seen=[];song=None;name='';since=0;quiet=False;car=None;gone=0;newest='';on=None;slow=0;shown=-REST;t=0
  def until(k):                              # when k must be gone, counted from the start of the song; a line after it waits for the line sent last
    i=k[1]
    return max((i+1)*CUE,shown+REST-since if words(i+1) else 0)+LATE
  def leave(t):                              # what was up until now: was that too long?
    nonlocal slow
    if on and on[0]:
      slow=max(slow,t-since-(until(on)-LATE))
      if t-since>until(on):bad.append('%s: %s %d stayed until %d ms'%(song,'the note at line' if on[0]=='♪' else 'line',on[1],t-since))
  for l in log:
    m=re.search(r'\s(\d+)\s+\d+ I (HOST|PROBE)\s*: (.*) @(\d+)\s*$',l)
    if not m:continue
    pid,who,say,t=m[1],m[2],m[3],int(m[4])
    if who=='HOST':
      if say.startswith('do car') and car is None:car=pid
      if pid==car and say=='do bye':gone=t
      if pid==car and not gone and say.startswith('GOT ') and say!='GOT null':
        text,n=say[4:].rsplit('|#',1);got.append((int(n),text,t))
      continue
    if say.startswith('FAULT'):bad.append(say)
    elif say.startswith('SONG '):
      if quiet:bad.append(song+': the change sent nothing')
      leave(t);on=None;song,name=say[5:].split('|');since=t;quiet=True
    elif say.startswith('PUT '):
      quiet=False;text,n=say[4:].rsplit('|#',1);newest=text
      if not gone:sent[int(n)]=(text,t)
      k=line(text)
      if not k:
        if stray(text):bad.append('at %d, %s: words of a song in an ordinary text: %s'%(t,song,text))
        leave(t);on=None;continue
      x=text.split('|');fine=True;age=t-since
      if x[0]!=name or x[2]!='ERA' or k[0] not in('','♪',song) or song=='half':bad.append('at %d, %s: sent %s'%(t,song,text));fine=False
      if not text.endswith('art=true'):bad.append(text+': no cover');fine=False
      if k[0]=='♪':
        i=max(0,age+EARLY)//CUE
        if words(i):i=max(0,age-LATE)//CUE    # a little late
        if words(i):bad.append('%s: a note at %d ms, where there are words'%(song,age));fine=False
        k=('♪',i)
      elif k[0]:
        if not words(k[1]) or age<k[1]*CUE-EARLY or age>(k[1]+1)*CUE+LATE:bad.append('%s: line %d at %d ms'%(song,k[1],age));fine=False
      if k[0] and x[1].split(' / ')[1:]!=after(song,k[1]):bad.append('%s: other lines to come: %s'%(song,x[1]));fine=False
      if k!=on:
        leave(t)
        if k[0]!='♪':shown=t
      on=k
      if fine and k[0]:put.setdefault(int(n),(song,k[0]))
    elif say.startswith('connected='):
      leave(t)                               # nothing new may have come, and that is the point
      k=re.match(r'connected=(\d+) engine=(\w+)',say);seen.append((int(k[1]),k[2]=='true'))
      if not seen[-1][1]:
        for whose,last in ('sent',newest),('received',got[-1][1] if got else ''):
          if last and line(last):bad.append('engine off, but the last %s is %s'%(whose,last))
  leave(t)
  high=0;again=0;way=[];come=set()
  for n,text,t in got:
    if n not in sent or sent[n][0]!=text or sent[n][1]>t:bad.append('received #%d %s, which was not sent like that'%(n,text));continue
    if n<high:bad.append('received #%d after #%d, back to an older one'%(n,high));continue
    if n==high:again+=1
    else:way.append(t-sent[n][1])
    high=n;come.add(n)
  def lines(s,which,note):return sum(1 for n in which if n in put and put[n][0]==s and (put[n][1]=='♪')==note)
  for how,which in ('sent',put),('received',come):
    for s in songs:
      if not lines(s,which,False):bad.append('%s: no line of its own %s'%(s,how))
    for s in noted:
      if not lines(s,which,True):bad.append('%s: no note %s'%(s,how))
  last=max(sent,default=0);late=sum(1 for n in sent if n>high)
  if late>(1 if last and gone and gone-sent[last][1]<200 else 0):bad.append('%d sent, the last ones never received'%late)
  if len(got)+late!=len(sent):bad.append('sent %d, received %d'%(len(sent),len(got))) # Android tells as often as it is told
  if seen!=(want or states(sdk)):bad.append('states '+str(seen))
  way.sort();n=len(songs)
  def count(which,note,of):return '%d of %d'%(sum(1 for s in of if lines(s,which,note)),len(of))
  return bad,'sent %d, received %d, %d of them the newest once more | songs with a line of their own: sent %s, received %s, least %d | with a note: sent %s, received %s | longest over its time %d ms | on the way: median %s ms, most %s ms | wrong %d'%(
    len(sent),len(got),again,count(put,False,songs),count(come,False,songs),min(lines(s,come,False) for s in songs),count(put,True,noted),count(come,True,noted),max(0,slow),way[len(way)//2] if way else '-',way[-1] if way else '-',len(bad))
def killed(log):
  """The log across the end of the app: a line is up, the app dies, the car is told so, and what it is given after that has no line of before."""
  # KILL is written just before the signal goes out. On a slow emulator the app lives on for a second and may send a line: it has ended when the car hears so.
  bad=[];up=None;app=set();after=set();kill=False;told=False;back=False;holds=None;sent=None;put=set();high=0
  for l in log:
    m=re.search(r'\s(\d+)\s+\d+ I (HOST|PROBE)\s*: (.*?)(?: @\d+)?\s*$',l)
    if not m:continue
    pid,who,say=m.groups()
    n=re.search(r'^GOT .*\|#(\d+)$',say)
    if n and not told:
      if int(n[1])<high and kill:bad.append('between the end and word of it, an older one: '+say)
      high=max(high,int(n[1]))
    if say=='KILL':kill=True
    elif who=='PROBE':
      (after if told else app).add(pid)
      if say.startswith('PUT '):
        put.add(say[4:])
        if not kill:sent=say[4:]
    elif say.startswith('GOT ') and not kill:up=say[4:]
    elif not kill:pass
    elif say.startswith('GOT ') and not told and say!='GOT null' and say[4:] not in put:bad.append('between the end and word of it, never sent: '+say)
    elif say=='DEAD':told=True
    elif say=='connected':back=told
    elif say.startswith(('GOT ','HOLDS ')):
      x=say.split(' ',1)[1]
      if say[0]=='H' and back:holds=x
      if told and x.count('|')>2 and (line(x) or stray(x)):bad.append('after the end: '+say)
  if not kill:bad.append('nothing was killed')
  if not up or not line(up) or not line(up)[0] or up!=sent:bad.append('no line was up: %s'%up)
  if not told:bad.append('the car was not told')
  if not back:bad.append('no new session')
  if holds is None:bad.append('nobody looked at the new session')
  if app&after or not after:bad.append('the same process, or none')
  return bad,'up before: %s | told of the end: %s | the new session holds: %s | process %s, then %s'%(up,told,holds,'/'.join(sorted(app)),'/'.join(sorted(after)))
if __name__=='__main__':
  if sys.argv[3:]==['killed']:
    bad,text=killed(open(sys.argv[1],encoding='utf-8',errors='replace'))
    print('\n'.join('WRONG '+b for b in bad));print(text);print('FAIL' if bad else 'PASS');sys.exit(bool(bad))
  again=dict(songs=['S1'],noted=['S1'],want=[(0,False),(2,True),(2,True)]) if sys.argv[3:]==['restart'] else {}
  bad,text=judge(open(sys.argv[1],encoding='utf-8',errors='replace'),int(sys.argv[2]) if len(sys.argv)>2 else 35,**again)
  print('\n'.join('WRONG '+b for b in bad));print(text);print('FAIL' if bad else 'PASS');sys.exit(bool(bad))
