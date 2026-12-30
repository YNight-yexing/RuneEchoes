import subprocess,socket,time,struct,os,zipfile
from pathlib import Path
project=Path(__file__).resolve().parents[1]
builds=sorted((project / 'Build').glob('*/Release/RuneEchoes/RuneEchoes.exe'))
base=builds[-1].parent if builds else project.parent
with zipfile.ZipFile(str(base/'app/Core.jar')) as z:
 assert 'runeechoes/Bridge.class' in z.namelist()
 assert not any(n.endswith('Test.class') for n in z.namelist())
with socket.socket() as probe:
 probe.bind(('127.0.0.1',0))
 address=probe.getsockname()
env=dict(os.environ)
env.pop('JAVA_HOME',None)
env['PATH']=os.environ['SystemRoot']+'\\System32'
p=subprocess.Popen([str(base/'RuneEchoes.exe'),str(address[1])],cwd=str(base),env=env,creationflags=subprocess.CREATE_NO_WINDOW)
try:
 for _ in range(20):
  if p.poll() is not None:raise RuntimeError(p.returncode)
  try:
   link=socket.create_connection(address,1)
   break
  except OSError:time.sleep(.15)
 else:raise TimeoutError()
 with link:
  link.settimeout(12)
  with link.makefile('rb') as stream:
   for event in [b'4 500 400\n',b'1 40\n2 40\n',b'1 38\n2 38\n']:
    link.sendall(event)
    length=struct.unpack('<I',stream.read(4))[0]
    assert 32<=length<=24000000
    assert len(stream.read(length))==length
    print("Received frame",length)
finally:
 if p.poll() is None:p.terminate()
 p.wait(timeout=8)
