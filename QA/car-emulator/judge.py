"""Reads the log: every metadata that the other process received against what the app sent. Fails on one line of another song."""
import re,sys
put={};got={};stale=received=songs=0
for l in open(sys.argv[1]):
  m=re.search(r'PUT (\S+) @(\d+)',l)
  if m:put[m[1]]=int(m[2])
  songs+=' SONG N' in l
  m=re.search(r'HOST\s*: GOT (.*) @(\d+)',l)
  if m and m[1]!='null':
    received+=1;artist,album=m[1].split('|')[1:3];k=re.search(r'([SN]\d+)-\d+',artist)
    if k:
      got[artist.replace('≈ ','')]=int(m[2])
      if not album.endswith(k[1]):stale+=1;print('STALE',m[1])
arrived=sum(k in got for k in put)
print('metadata received',received,'| lines sent',len(put),'arrived',arrived,'| songs',songs,'| stale',stale)
sys.exit(0 if put and arrived==len(put) and songs==20 and not stale else 1)
