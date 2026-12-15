"""Run from project root with Python 3, curl, FFmpeg and ffprobe. Samples are transient."""
import subprocess as sp, urllib.parse as u, json, tempfile, os, re
from pathlib import Path
def probe(row):
    url=row['u']
    print(row['t'],flush=True)
    for step in range(3):
        if not url.startswith('https://'):
            raise ValueError('Only HTTPS')
        status,_,url=sp.check_output(['curl','--proto','=https','-fsSL','--max-time','25','--max-filesize','9000000','-o','sample','-w','%{http_code} %{url_effective}',url]).decode().partition(' ')
        print(step,status,u.urlparse(url).hostname,flush=True)
        b=Path('sample').read_bytes()
        if b.startswith(b'#EXTM3U'):
            txt=b.decode()
            if 'METHOD=SAMPLE' in txt or 'METHOD=AES' in txt:
                raise ValueError('Skipped encrypted playlist')
            paths=[v for v in txt.splitlines() if v.strip() and not v.startswith('#')]
            print('Resolutions',re.findall(r'RESOLUTION=([0-9x]+)',txt))
            for line in txt.splitlines():
                if 'TYPE=SUBTITLES' in line or 'TYPE=CLOSED-CAPTIONS' in line:
                    print('Captions',re.findall('LANGUAGE="([^"]+)"',line))
            url=u.urljoin(url,paths[len(paths)//2].strip())
        else:
            sp.run(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height','-of','csv','sample'],check=True)
            sp.run(['ffmpeg','-v','error','-xerror','-i','sample','-t','2','-map','0:v:0','-map','0:a:0','-progress','pipe:1','-f','null','-'],check=True)
            return
    raise ValueError('No segment')
items=json.loads(Path('app/src/main/assets/seed.json').read_text())
with tempfile.TemporaryDirectory() as folder:
    os.chdir(folder)
    for item in items:
        if item['k']==1:
            try:probe(item)
            except Exception as error:print('FAILED',item['t'],error)
