"""Linux PTY only. No live UART."""
import os, select, subprocess, sys, tempfile, time
if sys.platform.startswith("linux"):
    import pty, termios, tty
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import struct
def pack_blocks(data):
    # Confirmed against all 1011 packets of the captured stock v9 update.
    for i,offset in enumerate(range(0,len(data),58)):
        payload=data[offset:offset+58]
        yield struct.pack('<HBBH',sum(payload)&0xffff,len(payload),2,i)+payload.ljust(58,b'\0')


def expected_ack(packet):
    return b'\0\0'+packet[2:6]+bytes(58)


QUIT_PACKET = bytes.fromhex('000000030000')+bytes(58)



SOURCE=Path('native/engine.c').read_text()
RESTORE='--stock' in sys.argv
if RESTORE:
    SOURCE='#define RESTORE_STOCK\n'+SOURCE
BOOT=b'firmware updata mode runing'
NORMAL=b'osKernel Start...\r\n'

def scenario(image,kind):
    with tempfile.TemporaryDirectory() as td:
        d=Path(td); master,slave=pty.openpty(); proc=None
        try:
            tty.setraw(slave); a=termios.tcgetattr(slave);a[2]|=termios.CLOCAL|termios.CREAD;a[4]=a[5]=termios.B115200;termios.tcsetattr(slave,termios.TCSANOW,a)
            (d/'engine.c').write_text(SOURCE.replace('"/dev/ttyHS1"', '"'+os.ttyname(slave)+'"'))
            subprocess.run([os.environ.get('CC','cc'),'-DHOST_TEST','-O2',str(d/'engine.c'),'-o',str(d/'engine')],check=True,capture_output=True)
            (d/'image').write_bytes(image)
            with (d/'image').open('rb') as f,(d/'log').open('wb') as log:
                proc=subprocess.Popen([str(d/'engine')],cwd=d,stdin=f,stdout=log,stderr=log)
                def wait_log(needle):
                    end=time.monotonic()+6
                    while time.monotonic()<end:
                        if needle in (d/'log').read_text():return
                        if proc.poll() is not None:break
                        time.sleep(.01)
                    raise AssertionError((kind,needle,(d/'log').read_text()))
                def read64():
                    out=b'';end=time.monotonic()+7
                    while len(out)<64:
                        assert select.select([master],[],[],max(0,end-time.monotonic()))[0],(kind,'RX timeout')
                        out+=os.read(master,64-len(out))
                    return out
                wait_log('READY STOCK V8 UART' if RESTORE else 'READY ALPHA 6 UART');os.write(master,BOOT);wait_log('WAIT_ARM')
                assert not select.select([master],[],[],.7)[0], 'bytes before authorization'
                if kind=='no-arm':
                    # No authorization: real 45 s deadline, continuously watch for TX.
                    assert not select.select([master],[],[],46)[0], 'TX without authorization'
                    assert proc.wait(timeout=3)==18
                elif kind=='unexpected-rx':
                    os.write(master,b'X');assert proc.wait(timeout=3)==18
                    assert not select.select([master],[],[],.1)[0]
                else:
                    (d/'arm').touch()
                    for i,p in enumerate(pack_blocks(image)):
                        got=read64();assert got==p,(i,got.hex(),p.hex())
                        if kind=='partial-ack' and i==7:
                            os.write(master,expected_ack(p)[:17]);assert proc.wait(timeout=3)==12;break
                        os.write(master,expected_ack(p))
                    else:
                        assert read64()==QUIT_PACKET;os.write(master,NORMAL);assert proc.wait(timeout=5)==0
                output=(d/'log').read_text()
                if kind in ('no-arm','unexpected-rx'):
                    assert 'FIRST_WRITE_ATTEMPT' not in output and 'BLOCKS_SENT 0' in output
                elif kind=='partial-ack':
                    assert 'IO_BYTES 17' in output and 'ACKS_VERIFIED 7' in output and 'QUIT_SENT 0' in output
                else:
                    assert all(x in output for x in ('ACKS_VERIFIED 1010','QUIT_SENT 1','STARTUP_MARKER 1','ENGINE_CODE 0'))
                print('PASS',kind,flush=True)
        finally:
            if proc is not None and proc.poll() is None:proc.kill();proc.wait()
            os.close(master);os.close(slave)

if __name__=='__main__':
    if not sys.platform.startswith('linux'): raise SystemExit('Linux PTY only')
    files=[f for f in sys.argv[1:] if f!='--stock']
    if files:
        image=Path(files[0]).read_bytes()
    else:
        # Match only an all-zero synthetic fixture in a temporary PTY-only source.
        import hashlib,re
        image=bytes(58568)
        words=','.join('0x'+x for x in re.findall('.{8}',hashlib.sha256(image).hexdigest()))
        SOURCE=re.sub(r'^#define IMG_HASH .*$', '#define IMG_HASH '+words,SOURCE,flags=re.M)
    assert SOURCE.count('"/dev/ttyHS1"')==1
    with ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(lambda k:scenario(image,k),('success','no-arm','unexpected-rx','partial-ack')))
