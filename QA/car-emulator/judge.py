"""Follows the log in time: every metadata that the app sent, against the song that was on at that very moment, and every one
that the other process received, against what was sent.

Fails when after a change one metadata carries a line of another song, or any line while only half a name is known; when a
change sends nothing; when one of the songs never shows a line of its own; when what was received is not what was sent, one
by one and in order, or newer; when a line comes without the cover; or when a step of run.sh ends in another state than it should."""
import re,sys
def states(sdk):
  off,on=(0,False),(2,True)
  return [off,off,on,on,on,(2,False) if sdk>=28 else on,on,off,on,off,on,on]
def judge(log,sdk=35):
  bad=[];sent=[];got=[];good={};seen=[];song=None;quiet=False;car=None;gone=False
  for l in log:
    m=re.search(r'\s(\d+)\s+\d+ I (HOST|PROBE)\s*: (.*) @(\d+)\s*$',l)
    if not m:continue
    pid,who,say,t=m[1],m[2],m[3],int(m[4])
    if who=='HOST':
      if say.startswith('do car') and car is None:car=pid
      if pid==car and say=='do bye':gone=t
      if pid==car and not gone and say.startswith('GOT '):got.append((say[4:],t))
      continue
    if say.startswith('FAULT'):bad.append(say)
    elif say.startswith('SONG '):
      if quiet:bad.append(song+': the change sent nothing')
      song=say[5:];quiet=True
      if song!='half':good.setdefault(song,0)
    elif say.startswith('PUT '):
      quiet=False
      if not gone:sent.append((say[4:],t))
      title,artist,album,art=say[4:].split('|');k=re.fullmatch(r'(?:≈ )?(\w+)-\d+',artist)
      if not k:continue
      if k[1]!=song or not album.endswith('•  '+song):bad.append('at %d, %s: %s with the name %s'%(t,song,artist,album))
      else:good[song]+=1
      if art!='art=true':bad.append(artist+' without the cover')
    elif say.startswith('connected='):
      k=re.match(r'connected=(\d+) engine=(\w+)',say);seen.append((int(k[1]),k[2]=='true'))
      if not seen[-1][1]:
        for name,all in ('sent',sent),('received',got):
          if all and re.search(r'\|(≈ )?\w+-\d+\|',all[-1][0]):bad.append('engine off, but the last %s is %s'%(name,all[-1][0]))
  for n in ['S1']+['N%d'%i for i in range(1,21)]:
    if not good.get(n):bad.append(n+' never showed a line of its own')
  if gone and len(sent)==len(got)+1 and gone-sent[-1][1]<200:sent.pop() # still on its way when the other left
  # Of two sent close together Android gives the newer one twice. Newer and already sent is right; older is not.
  newer=0
  if len(sent)!=len(got):bad.append('sent %d, received %d'%(len(sent),len(got)))
  for i,(x,t) in enumerate(got[:len(sent)]):
    if x==sent[i][0]:continue
    if any(x==y and u<=t for y,u in sent[i+1:i+4]):newer+=1
    else:bad.append('sent %s, received %s'%(sent[i][0],x))
  if seen!=states(sdk):bad.append('states '+str(seen))
  way=sorted(b[1]-a[1] for a,b in zip(sent,got)) or [0]
  return bad,'sent %d, received %d | songs with their own line %d of 21, least %d lines | newer one instead %d | on the way: median %d ms, most %d ms | wrong %d'%(len(sent),len(got),sum(v>0 for k,v in good.items() if k!='Mula'),min([v for k,v in good.items() if k!='Mula'] or [0]),newer,way[len(way)//2],way[-1],len(bad))
if __name__=='__main__':
  bad,text=judge(open(sys.argv[1],encoding='utf-8',errors='replace'),int(sys.argv[2]) if len(sys.argv)>2 else 35)
  print('\n'.join('WRONG '+b for b in bad));print(text);print('FAIL' if bad else 'PASS');sys.exit(bool(bad))
