#!/usr/bin/env python3
"""adbd de mentira en 127.0.0.1:5555: habla el protocolo real y ejecuta dentro de la réplica del televisor (bwrap)."""
import socket,struct,subprocess,sys,os,threading
W=sys.argv[1]; root=[False]
BW=['bwrap','--ro-bind','/usr','/usr','--symlink','usr/bin','/bin','--symlink','usr/lib','/lib','--symlink','usr/lib64','/lib64','--proc','/proc','--dev','/dev','--bind',W+'/cdata','/cdata','--bind',W+'/system','/system','--ro-bind',W+'/vendor','/vendor','--bind',W+'/data','/data','--ro-bind',W+'/stub','/stub','--setenv','PATH','/stub:/usr/bin']
def leer(s,n):
    b=b''
    while len(b)<n:
        x=s.recv(n-len(b))
        if not x: raise EOFError
        b+=x
    return b
def rec(s):
    c,a,b,l,_,m=struct.unpack('<4sIII II',leer(s,24)); return c,a,b,leer(s,l)
def env(s,c,a,b,d=b''): s.sendall(struct.pack('<4sIIIII',c,a,b,len(d),sum(d)&0xffffffff,struct.unpack('<I',c)[0]^0xffffffff)+d)
def atender(s):
    try:
        rec(s); env(s,b'AUTH',1,0,b'x'*20); c,a,_,_=rec(s); assert a==2
        env(s,b'AUTH',1,0,b'y'*20); c,a,_,d=rec(s); assert a==3 and len(d)>700
        env(s,b'CNXN',0x01000000,65536,b'device::')
        while True:
            c,l,_,d=rec(s)
            if c!=b'OPEN': continue
            v=d.rstrip(b'\0').decode(); env(s,b'OKAY',9,l)
            def manda(x):
                for i in range(0,len(x),60000): env(s,b'WRTE',9,l,x[i:i+60000]); assert rec(s)[0]==b'OKAY'
            if v=='root:': root[0]=True; manda(b'restarting adbd as root\n'); s.close(); return
            if v.startswith('exec:'):
                o=v[5:]
                if not root[0]: o=o.replace('id -u','echo 2000')
                manda(subprocess.run(BW+['dash','-c',o],stdout=subprocess.PIPE).stdout); env(s,b'CLSE',9,l)
            elif v=='sync:':
                buf=b''
                def pide(n):
                    nonlocal buf
                    while len(buf)<n: c,_,_,d=rec(s); assert c==b'WRTE'; buf+=d; env(s,b'OKAY',9,l)
                    r,buf=buf[:n],buf[n:]; return r
                t,n=struct.unpack('<4sI',pide(8)); ruta=pide(n).decode().split(',')[0]; dat=b''
                while True:
                    t,n=struct.unpack('<4sI',pide(8))
                    if t==b'DONE': break
                    dat+=pide(n)
                open(W+ruta,'wb').write(dat); manda(b'OKAY'+bytes(4)); env(s,b'CLSE',9,l)
    except (EOFError,OSError): pass
v=socket.socket(); v.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1); v.bind(('127.0.0.1',5555)); v.listen()
while True: threading.Thread(target=atender,args=(v.accept()[0],),daemon=True).start()
