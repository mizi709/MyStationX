"""Follows the log in time: what the other process received, against the song that was on at that moment.

Fails when a line of another song, or any line while only half a name is known, arrives after the first metadata of the
change; when that first metadata carries a line or is late; when one of the songs never shows a line of its own; when the
lines received are not the very lines sent, in order; or when a step of run.sh ends in another state than it should."""
import re,sys
LATE=1000 # ms from the change to the metadata without a line; an emulator without KVM is slow
def states(sdk):
  off,on=(0,False),(2,True)
  return [off,off,on,on,on,(2,False) if sdk>=28 else on,on,off,on,off,on,on]
def judge(log,sdk=35):
  bad=[];put=[];got=[];good={};seen=[];song=None;since=0;clean=True;last='';car=None;gone=False;delays=[];transit=0;count=0;cover=0
  for l in log:
    m=re.search(r'\s(\d+)\s+\d+ I (HOST|PROBE)\s*: (.*) @(\d+)\s*$',l)
    if not m:continue
    pid,who,say,t=m[1],m[2],m[3],int(m[4])
    if who=='PROBE':
      if say.startswith('SONG '):
        if song and not clean:bad.append('no metadata without a line after '+song)
        song=say[5:];since=t;clean=False;before=last
        if song!='half':good.setdefault(song,0)
      elif say.startswith('PUT ') and not gone:put.append(say[4:])
      elif say.startswith('connected='):
        k=re.match(r'connected=(\d+) engine=(\w+)',say);seen.append((int(k[1]),k[2]=='true'))
        if not seen[-1][1] and last:bad.append('engine off, but '+last+' is still shown')
      elif say.startswith('FAULT'):bad.append(say)
      continue
    if say.startswith('do car') and car is None:car=pid
    if pid!=car:continue
    if say=='do bye':gone=True
    if not say.startswith('GOT ') or say=='GOT null':continue
    part=say[4:].split('|');artist=part[1].replace('≈ ','');k=re.fullmatch(r'(\w+)-\d+',artist);count+=1
    if not k:
      last=''
      if not clean:clean=True;delays.append(t-since);(delays[-1]>LATE) and bad.append('%s: %d ms until the line was gone'%(song,delays[-1]))
      continue
    last=artist;got.append(artist);cover+=part[3]=='art=true'
    if not clean:
      if artist==before and t-since<=LATE:transit+=1 # sent before the change
      else:bad.append('at %d, %s: %s came before the line was taken away'%(t,song,artist))
    elif k[1]!=song:bad.append('at %d, %s: %s'%(t,song,artist))
    elif not part[2].endswith(song):bad.append('at %d, %s with the name %s'%(t,artist,part[2]))
    else:good[song]+=1
  for n in ['S1']+['N%d'%i for i in range(1,21)]:
    if not good.get(n):bad.append(n+' never showed a line of its own')
  if put!=got:bad.append('sent %d lines, received %d, or in another order'%(len(put),len(got)))
  if cover!=len(got):bad.append('%d lines without the cover'%(len(got)-cover))
  if seen!=states(sdk):bad.append('states '+str(seen))
  delays.sort()
  return bad,'metadata received %d | lines sent %d received %d, all with cover %s | songs with their own line %d of 21, least %d | line gone after ms: median %s most %s | in transit %d | wrong %d'%(count,len(put),len(got),cover==len(got),sum(v>0 for k,v in good.items() if re.fullmatch('S1|N\\d+',k)),min([v for k,v in good.items() if k!='Mula'] or [0]),delays[len(delays)//2] if delays else '-',delays[-1] if delays else '-',transit,len(bad))
if __name__=='__main__':
  bad,text=judge(open(sys.argv[1],encoding='utf-8',errors='replace'),int(sys.argv[2]) if len(sys.argv)>2 else 35)
  print('\n'.join('WRONG '+b for b in bad));print(text);print('FAIL' if bad else 'PASS');sys.exit(bool(bad))
