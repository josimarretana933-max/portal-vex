# Esculpe los modelos voxel (unidades: medio píxel) y hace una vista previa.
import random, math, struct, sys, os
from PIL import Image, ImageDraw
PIVOT={0:(0,0,0),1:(0,0,0),2:(-10,4,0),3:(10,4,0),4:(-4,24,0),5:(4,24,0),6:(10,4,0),7:(-10,4,0)}
def hx(h): return tuple(int(h[i:i+2],16) for i in (0,2,4))
class M:
    def __init__(s,seed): s.b=[{} for _ in range(8)]; s.r=random.Random(seed)
    def col(s,c,v=0.09):
        k=1+s.r.uniform(-v,v); return tuple(max(0,min(255,int(a*k))) for a in hx(c))
    def box(s,b,x0,y0,z0,x1,y1,z1,c,v=0.09,round_=False,rough=0):
        for x in range(x0,x1):
            for y in range(y0,y1):
                for z in range(z0,z1):
                    ex=(x==x0 or x==x1-1); ey=(y==y0 or y==y1-1); ez=(z==z0 or z==z1-1)
                    if round_ and ex+ey+ez>=2: continue
                    if rough and (ex or ey or ez) and s.r.random()<rough: continue
                    s.b[b][(x,y,z)]=s.col(c,v)
    def tufts(s,b,x0,y0,z0,x1,y1,z1,c,n,size=2,v=0.08):
        for _ in range(n):
            x=s.r.randint(x0,x1-size); y=s.r.randint(y0,y1-size); z=s.r.randint(z0,z1-size)
            k=s.col(c,0.16)
            for i in range(size):
                for j in range(size+s.r.randint(0,1)):
                    for l in range(size): s.b[b][(x+i,y+j,z+l)]=tuple(max(0,min(255,int(a*s.r.uniform(.96,1.04)))) for a in k)
    def put(s,b,x,y,z,c,v=0.04): s.b[b][(x,y,z)]=s.col(c,v)

def cara(m,skin,ojo,ceja):
    m.box(0,-8,-15,-7,8,0,8,skin,0.04,True)
    for sx in (-5,2):
        for i in range(3):
            m.put(0,sx+i,-9,-8,'f4f1ec'); m.put(0,sx+i,-8,-8,'f4f1ec')
        d=1 if sx<0 else 0
        for i in (d,d+1):
            m.put(0,sx+i,-9,-8,ojo); m.put(0,sx+i,-8,-8,'1d2430')
        m.box(0,sx-1,-11,-9,sx+4,-10,-7,ceja,0.1)
    m.box(0,-1,-8,-9,1,-5,-7,skin,0.03)
    m.box(0,-2,-3,-8,2,-2,-7,'a8655a',0.05)
    m.box(0,-9,-9,-2,-8,-5,1,skin,0.04); m.box(0,8,-9,-2,9,-5,1,skin,0.04)
def pelo(m,c,largo,vol=True):
    m.box(0,-9,-17,-6,9,-13,9,c,0.16,True,0.08)
    m.box(0,-9,-14,0,-7,-14+(18 if largo else 10),9,c,0.16,False,0.15)
    m.box(0,7,-14,0,9,-14+(18 if largo else 10),9,c,0.16,False,0.15)
    m.box(0,-8,-14,6,8,6 if largo else -3,10,c,0.16,True,0.12)
    m.box(0,-8,-15,-9,6,-12,-6,c,0.16,True,0.2)
    if vol:
        m.tufts(0,-9,-20,-7,7,-15,8,c,34,3)
        m.tufts(0,-8,-16,-10,3,-12,-6,c,9,2)
def barba(m,c,largo=8):
    m.box(0,-8,-5,-9,8,2,-6,c,0.17,True,0.12)
    m.box(0,-6,1,-10,6,largo-3,-6,c,0.17,True,0.15)
    m.box(0,-4,largo-4,-9,4,largo-1,-7,c,0.17,True,0.2)
    m.box(0,-9,-9,-7,-7,-2,-2,c,0.17,False,0.2); m.box(0,7,-9,-7,9,-2,-2,c,0.17,False,0.2)
    m.tufts(0,-8,-5,-11,8,largo-1,-7,c,30,2)
    m.box(0,-5,-6,-11,5,-3,-9,c,0.14,True)
    for x in (-6,-5,4,5): m.put(0,x,-3,-11,c,.15); m.put(0,x,-2,-11,c,.15)
    m.box(0,-2,-3,-10,2,-2,-9,'a8655a',0.05)
def cuerpo(m,tunica,manga,pant,bota,cuero,skin,falda2=None,pecho=None,largo=10):
    m.box(1,-9,0,-5,9,23,5,tunica,0.09,True)
    if pecho:
        m.box(1,-8,3,-6,8,17,-4,pecho,0.1,True,0.04); m.box(1,-8,3,4,8,17,6,pecho,0.1,True)
    for i in range(17):  # correa cruzada
        for k in range(3): m.put(1,-8+i+k-1,2+i,-7,cuero,.12)
    m.box(1,-10,17,-7,10,21,7,cuero,0.12,True)
    m.box(1,-2,17,-8,2,21,-7,'d6a93a',0.1)
    m.box(1,-9,19,-9,-5,25,-6,cuero,0.14,True); m.box(1,5,20,-8,8,24,-6,'8a5a36',0.14,True)
    for x in range(-10,10,4):  # faldón irregular
        for z0,z1 in ((-7,-5),(5,7)):
            fin=21+largo+m.r.randint(-3,3)
            c=tunica if (x//4)%2==0 or not falda2 else falda2
            m.box(1,x,21,z0,x+4,fin,z1,c,0.12,False,0.05)
    m.box(1,-10,21,-5,-8,28,5,tunica,0.12); m.box(1,8,21,-5,10,28,5,tunica,0.12)
    for b,x0 in ((2,-7),(3,-3)):  # brazos gruesos
        m.box(b,x0,-4,-5,x0+10,8,5,manga,0.1,True)
        m.box(b,x0+1,8,-4,x0+9,12,4,skin,0.05)
        m.box(b,x0,11,-5,x0+10,18,5,cuero,0.13,True)
        for y in (12,15): m.box(b,x0,y,-6,x0+10,y+1,6,'3a2618',0.1,True)
        m.box(b,x0+1,17,-5,x0+9,23,4,skin,0.06,True)
    for b in (4,5):
        o=-1 if b==4 else 1
        def c(x0,y0,z0,x1,y1,z1,col,v,r=False,rough=0): m.box(b,x0+o,y0,z0,x1+o,y1,z1,col,v,r,rough)
        c(-4,0,-4,4,14,4,pant,0.1)
        c(-4,11,-5,4,14,5,'9a7350',0.12,True)
        c(-4,13,-5,4,22,5,bota,0.11,True)
        c(-4,19,-8,4,24,5,bota,0.11,True)
        c(-4,23,-8,4,24,5,'2a1c14',0.08)
        for y in (15,18): c(-5,y,-6,5,y+1,6,'8a6038',0.1,True,0.1)
def capa(m,piel,borde):
    m.box(1,-11,-1,-7,11,4,7,piel,0.06,True,0.2)
    m.tufts(1,-12,-2,-8,12,6,-4,piel,46,2,0.06)
    m.tufts(1,-12,-2,3,12,8,8,piel,40,2,0.06)
    for b,x0 in ((2,-8),(3,-3)):
        m.box(b,x0,-6,-6,x0+11,1,6,piel,0.07,True,0.18)
        m.tufts(b,x0,-7,-6,x0+11,2,6,piel,30,2,0.06)
        m.box(b,x0,1,-6,x0+11,4,6,borde,0.12,True,0.3)
def espada(m):
    b=7
    m.box(b,-3,18,-2,-1,22,2,'4e3222')
    m.box(b,-4,19,-4,0,21,-2,'7d828c')
    for i in range(22):
        y=19+i*2//3; z=-4-i*3//4
        m.box(b,-4,y,z-1,-1,y+(4 if i<19 else 2),z+1,'b9c0c8' if i%4 else 'e4e9ee',0.07)
def escudo(m,c='8a6a4c'):
    cy,cz=10,-1
    for y in range(-6,28):
        for z in range(-16,15):
            r=math.hypot(y-cy,z-cz)
            if r<=15.5:
                col=c
                if r>13: col='5d5048'
                elif 7<r<9 or (int(math.atan2(y-cy,z-cz)*3.8)%2==0 and 9<=r<=13): col='b39a78'
                elif r<3: col='c9c4bc'
                elif (y+z)%5==0: col='6b4e36'
                for x in range(8,10+(2 if r<13 else 1)+(2 if r<3 else 0)):
                    m.put(6,x,y,z,col,.12)
def hacer(n):
    m=M(n)
    P={'aventurero':('f0b489','2f6fb0','7a4a2c'),}
    if n=='aventurero':
        cara(m,'f1b78d','3a7fc4','5a3520'); pelo(m,'7d4a28',False); barba(m,'b0632f')
        cuerpo(m,'6fa6cb','5f93bd','6a4630','5a3a26','6e472c','eeb084','e6dcc4','c7ab88')
        capa(m,'ece3d0','7497ad')
        for x,y in ((-2,6),(-1,6),(0,6),(1,6),(-1,5),(0,5),(-1,7),(0,7),(-1,8),(0,8),(-3,6),(2,6)): m.put(1,x,y,-7,'f2ead8')
        escudo(m); espada(m)
    elif n=='guerrera':
        cara(m,'f0b892','3f8f4f','8a3a1c'); pelo(m,'c4522a',True)
        m.box(0,-3,-14,9,3,14,13,'c4522a',0.16,True,0.15)
        for x in (-10,7): m.box(0,x,-13,-8,x+3,5,-5,'c4522a',0.16,True,0.12)
        cuerpo(m,'8f3430','7c8290','4a342a','55372a','5c3a26','eeb084','c9b28e','9aa0ac',9)
        capa(m,'d8cab0','7c8290'); escudo(m,'7a3a30'); espada(m)
    elif n=='erudito':
        cara(m,'d9a074','6a4a30','1c1a20'); pelo(m,'2c2830',False)
        cuerpo(m,'33507a','2f4a72','4a3428','2a2630','6e472c','d39a72','d8c08a',None,14)
        m.box(1,-10,0,5,10,32,8,'27406a',0.1,True,0.03)
        m.box(1,6,14,-9,11,23,-6,'7a4a2c',0.12,True); m.box(1,7,15,-10,10,16,-9,'d6a93a')
        for sx in (-6,1):
            for i in range(6): m.put(0,sx+i,-10,-10,'d6a93a'); m.put(0,sx+i,-6,-10,'d6a93a')
            for j in range(-10,-5): m.put(0,sx,j,-10,'d6a93a'); m.put(0,sx+5,j,-10,'d6a93a')
        m.put(0,-1,-9,-10,'d6a93a'); m.put(0,0,-9,-10,'d6a93a')
    elif n=='temple_keeper':
        cara(m,'d99a70','5a7f9f','e8e8ec'); pelo(m,'e6e6ea',True,False); barba(m,'e6e6ea',16)
        cuerpo(m,'e4d9bd','ded2b4','b8a786','7d6a58','a9885a','d39a72','cbb89a',None,22)
        m.box(0,-10,-19,-4,10,-16,10,'cbb89a',0.08,True); m.box(0,-11,-16,-1,-9,2,10,'cbb89a'); m.box(0,9,-16,-1,11,2,10,'cbb89a'); m.box(0,-9,-16,8,9,4,11,'cbb89a')
    elif n=='king':
        cara(m,'f0b489','3a6f9f','8a5a30'); pelo(m,'a9743f',False); barba(m,'a9743f',10)
        cuerpo(m,'a32c35','8f2530','3a3038','26242a','8a6a30','eeb084','d9b56c',None,20)
        capa(m,'eeeae2','8f2530'); m.box(1,-11,2,6,11,40,8,'8f2530',0.09,False,0.03)
        m.box(0,-9,-21,-8,9,-18,9,'e0b43c',0.1,True)
        for x in (-9,-5,-1,3,7): m.box(0,x,-25,-8,x+2,-21,-6,'e0b43c'); m.box(0,x,-24,7,x+2,-21,9,'e0b43c')
        m.box(0,-1,-21,-9,1,-19,-8,'c0303a')
    elif n=='witch':
        cara(m,'e8c6aa','3fae55','1c1a20'); pelo(m,'26222c',True,False)
        cuerpo(m,'3f6b52','6b3f7a','2a2630','22352c','7a2f3a','e0bc9e','6b3f7a',None,22)
        m.box(0,-14,-16,-14,14,-14,14,'5e3370',0.09,True)
        for i in range(7):
            h=7-i; m.box(0,-h+i//2,-19-i*3,-h+i,h+i//2,-16-i*3,h+i,'6b3f7a',0.09,True)
        m.box(0,-8,-19,-8,8,-17,8,'d6a93a',0.1)
    elif n=='blacksmith':
        cara(m,'c58560','4a3020','1c1a20'); barba(m,'2a2422',8)
        cuerpo(m,'5a4636','c58560','4a3428','2a2630','3a2a20','c58560',None,None,8)
        m.box(1,-7,6,-8,7,34,-6,'4a2f1e',0.12,True)
    elif n=='guard':
        cara(m,'efb68c','4a6a8a','4e3222')
        cuerpo(m,'2f4a6b','8a8f99','2f3a50','5d626c','4a3428','eeb084',None,'9aa0ac',10)
        capa(m,'7c828e','5d626c'); escudo(m,'2f4a6b'); espada(m)
        m.box(0,-9,-18,-8,9,-11,9,'9aa0ac',0.1,True); m.box(0,-1,-12,-10,1,-5,-8,'8a8f99')
        m.box(0,-10,-12,-4,-8,0,9,'7c828e'); m.box(0,8,-12,-4,10,0,9,'7c828e'); m.box(0,-1,-23,-5,1,-18,8,'b9303a',0.14,False,0.2)
    elif n=='merchant':
        cara(m,'d99a70','5a4020','3a2418'); barba(m,'5a3a26',8)
        cuerpo(m,'d2ad62','3f7040','6a5846','55372a','7a4a2c','d39a72','3f7040',None,14)
        m.box(0,-11,-18,-10,11,-14,11,'3f7040',0.1,True); m.box(0,-7,-22,-6,7,-18,7,'3f7040',0.1,True); m.tufts(0,5,-27,0,9,-19,3,'c0303a',8,2)
        m.box(1,-9,2,5,9,20,14,'8a6038',0.13,True,0.04); m.box(1,-10,-2,6,10,3,12,'c9b28e',0.12,True)
    elif n=='innkeeper':
        cara(m,'f0b489','6a8a3a','7a4a28'); pelo(m,'a46a38',True,False); m.box(0,-5,-22,0,5,-16,9,'a46a38',0.16,True,0.08)
        cuerpo(m,'93353a','e4d9bd','55372a','4e3222','7a4a2c','eeb084',None,None,20)
        m.box(1,-7,18,-9,7,40,-7,'ebe3cf',0.06,False,0.02)
    else:
        cara(m,'d99a70','5a7a3a','8a6a20'); pelo(m,'d9b04a',False,False)
        cuerpo(m,'4f7a46','e4d9bd','7d6a58','55372a','7a5a36','d39a72',None,None,9)
        m.box(0,-14,-17,-14,14,-15,14,'d9bc6c',0.16,True,0.05); m.box(0,-9,-22,-8,9,-17,9,'cdaf60',0.16,True)
        m.box(0,-9,-19,-9,9,-17,10,'8f3430',0.1,True)
    return m

D=[(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]
def esquinas(x,y,z,d):
    n=D[d]; a=[i for i in range(3) if n[i]==0]; f=[i for i in range(3) if n[i]][0]
    out=[]
    for u,v in ((0,0),(1,0),(1,1),(0,1)):
        p=[x,y,z]; p[f]+=1 if n[f]>0 else 0; p[a[0]]+=u; p[a[1]]+=v
        out.append((p,(a[0],1 if u else -1),(a[1],1 if v else -1)))
    return out
def caras(g):
    for (x,y,z),c in g.items():
        for d,n in enumerate(D):
            nb=(x+n[0],y+n[1],z+n[2])
            if nb in g: continue
            vs=[]
            for p,(a,da),(b,db) in esquinas(x,y,z,d):
                l1=list(nb); l1[a]+=da; l2=list(nb); l2[b]+=db; l3=list(l1); l3[b]+=db
                s1=tuple(l1) in g; s2=tuple(l2) in g; s3=tuple(l3) in g
                ao=3 if s1 and s2 else s1+s2+s3
                vs.append((p,[1,.84,.70,.56][ao]))
            yield d,c,vs
def exportar(n,m,ruta):
    out=bytearray()
    for b in range(8):
        fs=list(caras(m.b[b]))
        out+=struct.pack('>i',len(fs))
        for d,c,vs in fs:
            out.append(d)
            for p,ao in vs:
                out+=struct.pack('>bbb',*p); out.append(int(ao*255))
            out+=bytes(c)
    open(ruta,'wb').write(out)
def vista(m,yaw,S=7,huesos=(0,1,2,3,4,5,6,7)):
    W,H=80*S,96*S; im=Image.new('RGB',(W,H),(175,188,196)); dr=ImageDraw.Draw(im)
    cy,sy=math.cos(yaw),math.sin(yaw); el=0.22
    L=(-.45,-.75,-.5); k=math.sqrt(sum(a*a for a in L)); L=[a/k for a in L]
    polys=[]
    for b in huesos:
        px,py,pz=PIVOT[b]
        for d,c,vs in caras(m.b[b]):
            n=D[d]
            def rot(x,y,z):
                X=x*cy+z*sy; Z=-x*sy+z*cy
                return X, y*math.cos(el)+Z*math.sin(el), Z*math.cos(el)-y*math.sin(el)
            nx,ny,nz=rot(*n)
            if nz>=0: continue
            luz=.62+.5*max(0,nx*L[0]+ny*L[1]+nz*L[2])
            pts=[rot(p[0]+px,p[1]+py,p[2]+pz) for p,_ in vs]
            ao=sum(a for _,a in vs)/4
            polys.append((sum(p[2] for p in pts)/4,[(W/2+p[0]*S,H*0.36+p[1]*S) for p in pts],tuple(min(255,int(v*luz*ao)) for v in c)))
    for _,p,c in sorted(polys,key=lambda t:-t[0]): dr.polygon(p,fill=c)
    return im
NOMBRES=['aventurero','guerrera','erudito','temple_keeper','king','witch','blacksmith','guard','merchant','innkeeper','farmer']
if __name__=='__main__':
    if sys.argv[1]=='export':
        os.makedirs(sys.argv[2],exist_ok=True)
        for n in NOMBRES:
            m=hacer(n); exportar(n,m,f'{sys.argv[2]}/{n}.bin'); print(n,os.path.getsize(f'{sys.argv[2]}/{n}.bin'))
    else:
        ns=sys.argv[2:]; ims=[vista(hacer(n),0.42) for n in ns]
        cols=min(4,len(ims)); filas=(len(ims)+cols-1)//cols
        S=Image.new('RGB',(ims[0].width*cols,ims[0].height*filas),(175,188,196))
        for i,im in enumerate(ims): S.paste(im,(i%cols*im.width,i//cols*im.height))
        S.save(sys.argv[1])
