"""Follows the log in time. Every metadata has a number. What the app sent is held against the song that was on at that very
moment, and what the other process received against the numbers.

Fails when a metadata carries a line of another song or without the name of its own above it, or any line while only half a name is known; when a change sends nothing;
when one of the songs has no line of its own among those sent, or none among those received; when something is received that
was not sent like that, or an older one after a newer; when one is missing with nothing newer in its place, or the last one
never comes; when a line comes without the cover; or when a step of run.sh ends in another state than it should.
Received is not seen: what a head unit shows is for a car or Google's Desktop Head Unit to say."""
import re,sys
SONGS=['S1']+['N%d'%i for i in range(1,21)]+['M1']
def states(sdk):
  off,on=(0,False),(2,True)
  return [off,off,on,on,on,(2,False) if sdk>=28 else on,on,off,on,off,on,on]
def line(text):
  title,artist=text.split('|')[:2]
  if artist=='♪':return title.split('•  ')[-1]
  k=re.fullmatch(r'(?:≈ )?(\w+)-\d+',artist);return k and k[1]
def named(text,song): # the song above its line, the station beside them
  x=text.split('|');return x[0].endswith('•  '+song) and x[2]=='ERA'
def judge(log,sdk=35):
  bad=[];sent={};got=[];put={};come={};seen=[];song=None;quiet=False;car=None;gone=0;newest=''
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
      song=say[5:];quiet=True
    elif say.startswith('PUT '):
      quiet=False;text,n=say[4:].rsplit('|#',1);newest=text
      if not gone:sent[int(n)]=(text,t)
      k=line(text)
      if not k:continue
      if k!=song or not named(text,song):bad.append('at %d, %s: sent %s'%(t,song,text))
      elif '♪' not in text:put[song]=put.get(song,0)+1
      if not text.endswith('art=true'):bad.append(text+': no cover')
    elif say.startswith('connected='):
      k=re.match(r'connected=(\d+) engine=(\w+)',say);seen.append((int(k[1]),k[2]=='true'))
      if not seen[-1][1]:
        for name,last in ('sent',newest),('received',got[-1][1] if got else ''):
          if last and line(last):bad.append('engine off, but the last %s is %s'%(name,last))
  high=0;again=0;way=[]
  for n,text,t in got:
    if n not in sent or sent[n][0]!=text or sent[n][1]>t:bad.append('received #%d %s, which was not sent like that'%(n,text));continue
    if n<high:bad.append('received #%d after #%d, back to an older one'%(n,high));continue
    if n==high:again+=1
    else:way.append(t-sent[n][1])
    high=n;k=line(text)
    if k and '♪' not in text and named(text,k):come[k]=come.get(k,0)+1
  for n,why in ('sent',put),('received',come):
    for s in SONGS:
      if not why.get(s):bad.append('%s: no line of its own %s'%(s,n))
  last=max(sent,default=0);late=sum(1 for n in sent if n>high)
  if late>(1 if last and gone and gone-sent[last][1]<200 else 0):bad.append('%d sent, the last ones never received'%late)
  if len(got)+late!=len(sent):bad.append('sent %d, received %d'%(len(sent),len(got))) # Android tells as often as it is told
  if seen!=states(sdk):bad.append('states '+str(seen))
  way.sort();n=len(SONGS)
  return bad,'sent %d, received %d, %d of them the newest once more | songs with a line of their own: sent %d of %d, received %d of %d, least %d | on the way: median %s ms, most %s ms | wrong %d'%(
    len(sent),len(got),again,sum(s in put for s in SONGS),n,sum(s in come for s in SONGS),n,min(come.get(s,0) for s in SONGS),way[len(way)//2] if way else '-',way[-1] if way else '-',len(bad))
if __name__=='__main__':
  bad,text=judge(open(sys.argv[1],encoding='utf-8',errors='replace'),int(sys.argv[2]) if len(sys.argv)>2 else 35)
  print('\n'.join('WRONG '+b for b in bad));print(text);print('FAIL' if bad else 'PASS');sys.exit(bool(bad))
