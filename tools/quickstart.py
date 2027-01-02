"""Optional player handout. Uses Pillow and local fonts, with no game or third-party art assets."""
from PIL import Image, ImageDraw, ImageFont
from pathlib import Path
from functools import lru_cache
import argparse
import math
import os
ROOT=Path(__file__).resolve().parents[1]
fonts=Path(os.environ.get("WINDIR","."))/"Fonts"
args=argparse.ArgumentParser(description=__doc__)
args.add_argument("--font", type=Path, default=fonts/"NotoSansSC-VF.ttf", help="Noto Sans SC variable font")
args.add_argument("--mono", type=Path, default=fonts/"consolab.ttf", help="Bold monospace font")
args.add_argument("--out", type=Path, default=ROOT/"build"/"quickstart-0.4.0.png")
opts=args.parse_args()
if not opts.font.is_file() or not opts.mono.is_file():
    args.error("Provide --font and --mono, or install the fonts listed in docs.")
S=2
W,H=1320,2112
im=Image.new('RGB',(W*S,H*S),'#f4f2e8')
d=ImageDraw.Draw(im)
green='#103d37';pine='#11624d';ink='#183b36';body='#304f47';light='#efefdf';white='#fffef9';gold='#F8D783'
@lru_cache(None)
def font(size,bold):
    f=ImageFont.truetype(str(opts.font if bold!=2 else opts.mono),int(S*size))
    if bold!=2:f.set_variation_by_axes([770 if bold else 490])
    return f
def text(x,y,s,n=32,color=ink,bold=0,a='lm',mw=None):
    while mw and d.textlength(s,font=font(n,bold))>mw*S and n>18:n-=1
    f=font(n,bold)
    bb=d.textbbox((x*S,y*S),s,font=f,anchor=a)
    assert bb[0]>=-1 and bb[2]<W*S,(s,bb)
    d.text((S*x,S*y),s,fill=color,font=f,anchor=a)
def box(x,y,r,b,c,rad=0,outline=None,th=1):
    d.rounded_rectangle((x*S,y*S,r*S,b*S),rad*S,fill=c,outline=outline,width=th*S)
def pts(q):return [(round(x*S),round(y*S)) for x,y in q]
def line(q,c,w=3):
    d.line(pts(q),fill=c,width=max(1,round(w*S)),joint='curve')
def poly(q,c,edge=None,w=3):
    d.polygon(pts(q),fill=c)
    if edge:line(q+q[:1],edge,w)
def oval(x,y,r,c):d.ellipse(((x-r)*S,(y-r)*S,(x+r)*S,(y+r)*S),fill=c)
def card(y,b):
    box(54,y+5,1266,b+6,'#e4e4d6',28)
    box(54,y,1266,b,white,28,'#d8decf',2)
def tag(x,y,w,label,c,t=white,n=28,mono=False):
    box(x,y,x+w,y+55,c,14)
    text(x+w/2,y+26,label,n,t,2 if mono else 1,'mm',w-17)
def sparkle(x,y,z,col):
    poly([(x,y-z),(x+z*.23,y-z*.22),(x+z*.85,y),(x+z*.23,y+z*.22),(x,y+z),(x-z*.23,y+z*.22),(x-z*.85,y),(x-z*.23,y-z*.22)],col)
def arrow(x,y,r,c):
    line([(x,y),(r,y)],c,6);line([(r-12,y-12),(r,y),(r-12,y+12)],c,6)
def dotline(coords,col):
    for (x1,y1),(x2,y2) in zip(coords,coords[1:]):
        m=max(1,round(math.hypot(x2-x1,y2-y1)/18))
        for i in range(m):oval(x1+(x2-x1)*i/m,y1+(y2-y1)*i/m,3.5,col)
class Model:
    def __init__(self,x,y,s=1.0):
        self.x=x;self.y=y;self.s=s
    def rect(self,x,y,w,h,c):
        i=self.s
        box(self.x+x*i,self.y+y*i,self.x+(x+w)*i,self.y+(y+h)*i,c)
    def poly(self,q,c,edge=None,w=2):
        poly([(self.x+x*self.s,self.y+y*self.s)for x,y in q],c,edge,w*self.s)
    def seg(self,q,c,w=2):
        line([(self.x+x*self.s,self.y+y*self.s)for x,y in q],c,w*self.s)
    def cube(self,x,y,w,h,depth,top,front,right,edge='#253b34'):
        self.poly([(x,y),(x+w,y),(x+w+depth,y-depth*.68),(x+depth,y-depth*.68)],top,edge,2.5)
        self.poly([(x+w,y),(x+w+depth,y-depth*.68),(x+w+depth,y+h-depth*.68),(x+w,y+h)],right,edge,2.5)
        self.poly([(x,y),(x+w,y),(x+w,y+h),(x,y+h)],front,edge,2.5)
    def barrel(self,fancy=True):
        a='#492d24';self.cube(-54,-88,93,88,19,'#edb765','#bf713b','#97502c',a)
        for i in range(5):
            x=-51+i*18
            self.rect(x,-85,14,83,['#df9750','#ce8343','#d99344','#e8a75b','#c47a3d'][i])
            self.seg([(x,-87),(x+19,-99)],'#a86336',1.5)
            self.rect(x+2,-84,2,80,'#ecb761')
            self.rect(x+10,-67,2,23,'#b76a37')
        for y in [-78,-23]:
            self.rect(-54,y,94,13,'#303e39')
            self.rect(-53,y+1,92,8,'#377969' if fancy else '#726857')
            self.rect(-53,y+1,92,2,'#71baa0' if fancy else '#bfb49d')
            self.poly([(39,y),(58,y-13),(58,y),(39,y+13)],'#235448' if fancy else '#584c40',a,1)
            for x in [-46,28]:self.rect(x,y+4,4,4,'#d5dbb9')
        if fancy:
            self.poly([(-33,-53),(-6,-71),(21,-53),(21,-31),(-6,-15),(-33,-31)],'#195543','#243d36')
            self.seg([(-28,-51),(-6,-64),(16,-51),(16,-34),(-6,-21),(-28,-34),(-28,-51)],'#8dd2ac',2)
            self.rect(-11,-58,10,29,'#ffc85e');self.rect(-21,-48,30,10,'#ffe6a1')
        else:
            self.rect(-16,-54,20,17,a);self.rect(-13,-52,13,10,'#9c704e');self.rect(-9,-50,7,5,'#54443d')
    def lamp(self):
        self.seg([(-10,-60),(-10,-75),(10,-75),(10,-60)],'#34484c',5)
        self.cube(-25,-48,40,40,10,'#fff5b0','#ffd94d','#f28a30','#283b3b')
        self.rect(-20,-43,31,28,'#fff2a4');self.rect(-13,-41,13,24,'#ffffda')
        for x in [-25,11]:self.rect(x,-46,4,38,'#9a5827')
        self.cube(-28,-54,46,9,10,'#8d9273','#435759','#273d42')
        self.cube(-16,-61,25,7,7,'#bcac75','#6d7160','#394951')
        self.cube(-29,-8,48,9,10,'#96744e','#42565a','#263b40')
    def fire(self):
        for y in [-14,-30]:
            self.cube(-50,y,88,15,21,'#bb7736','#96502b','#724329','#482820')
            self.rect(-45,y+1,78,3,'#eaac61')
            for x in [-43,19]:self.rect(x,y+7,14,3,'#743d25')
        for x in [-36,24]:self.cube(x,-43,13,10,21,'#b27749','#e4aa62','#754329','#482820')
        for i,(x,h) in enumerate([(-24,32),(18,34),(-4,60)]):
            for m,c in [(1,'#d65023'),(.73,'#ff9122'),(.48,'#ffdb56'),(.27,'#fffaca')]:
                self.poly([(x-19*m,-35),(x-19*m,-40-h*m*.2),(x-8*m,-40-h*m*.45),(x-8*m,-36-h*m*.75),(x+3*m,-36-h*m),(x+8*m,-36-h*m*.46),(x+18*m,-35-h*m*.3),(x+18*m,-35)],c)
        for x,y in [(-27,-89),(19,-115),(32,-91),(-7,-124)]:self.rect(x,y,4,7,'#fca931')
    def machine(self,kind):
        copper=kind=='hammer'
        self.cube(-53,-86,90,86,18,'#ffc78b' if copper else '#a1c3b7','#a55a34' if copper else '#567c77','#674130' if copper else '#384e4b')
        for y in [-83,-16]:
            self.rect(-51,y,87,10,'#e48e4f' if copper else '#87a89f')
            for x in [-46,27]:self.rect(x,y+3,5,5,'#263c38')
        self.rect(-44,-70,72,52,'#243c39')
        if copper:
            for i in range(5):
                self.rect(-36+i*12,-44-4*(i%2),8,20,'#e66e2c')
                self.rect(-36+i*12,-38-4*(i%2),8,14,'#ffdb72')
            self.cube(-29,-97,16,12,9,'#547069','#39504a','#33433e')
            self.cube(3,-104,17,19,9,'#849b94','#556762','#263836')
            self.rect(-33,-64,51,13,'#d28a48');self.rect(-23,-59,30,5,'#ffefaa')
        elif kind=='paper':
            for j in [5,2,0]:
                self.poly([(-34+j,-37+j),(0+j,-63+j),(15+j,-54+j),(-18+j,-29+j)],'#e7ede6' if j else '#fffde9','#90aba3')
            self.seg([(-21,-40),(-2,-54)],'#a1b7aa',2)
        else:
            self.seg([(-27,-25),(0,-51)],'#e9bc71',4)
            self.poly([(-26,-43),(-1,-67),(13,-54),(-13,-30)],'#fff3dd')
            for k in [0,12]:self.poly([(-26+k,-43-k),(-19+k,-50-k),(-6+k,-37-k),(-13+k,-30-k)],'#e95345')
            self.poly([(-9,-63),(16,-68),(13,-46)],'#f9654c')
    def shaft(self):
        self.cube(-58,-50,105,14,13,'#f6db9b','#ba823e','#91602c')
        for x in [-50,-19,13]:
            self.cube(x,-64,16,42,12,'#d6e0cf','#83978e','#526b66')
            self.rect(x+2,-62,4,38,'#e1ead0')
    def rune(self):
        self.poly([(-18,-22),(-8,-55),(17,-75),(27,-40),(9,-11),(-12,0)],'#a47ae9','#453878',4)
        self.poly([(-16,-23),(-5,-54),(15,-72),(5,-39)],'#e3cfff')
        self.poly([(5,-39),(15,-71),(24,-41),(8,-13)],'#8050ca')
        self.poly([(-12,-3),(-14,-22),(5,-36),(7,-12)],'#623e9d')
        self.seg([(-16,-22),(4,-39),(15,-71)],'#fff1ff',3)
# Header
box(0,0,W,282,green)
for x in range(750,W,30):
    for y in range(12,265,30):oval(x,y,1.5,'#2b5345')
tag(66,43,151,'轻工坊','#e8d28f',green,30)
text(247,70,'0.4.0    /    PAPER  26.3',28,'#caddc4',2)
text(60,152,'营地与远行',75,'#fffdf2',1)
text(66,238,'右键工坊指南针，或输入 /wf 打开首页',32,'#ceebd7',0)
Model(967,245,1.15).cube(-112,-15,282,20,58,'#64924e','#405d44','#2d5443','#1a4336')
Model(936,223,1.37).barrel()
Model(933,85,.89).lamp()
Model(1127,222,1.19).fire()
for x,y,r in [(795,120,14),(814,182,7),(1020,78,14),(1230,128,7),(1152,44,7),(856,49,6)]:sparkle(x,y,r,'#ffdb83')
box(0,277,W,282,'#e7c474')
# Recipe
card(319,626)
tag(88,350,128,'开 局',pine)
text(240,376,'做一个补给柜',40,ink,1)
tag(1029,351,202,'/wf depot','#e2eee3',pine,29,True)
Model(145,523,.77).barrel(False)
text(216,487,'木桶 ×1',32,ink,1)
text(397,484,'+',50,pine,1,'mm')
box(442,431,898,545,'#f0f3e7',19)
Model(495,514,.61).shaft()
text(540,487,'机械主轴',27,ink,1)
text(667,487,'或',26,'#768078',0)
Model(732,517,.80).rune()
text(773,487,'微光印记',27,ink,1)
arrow(919,487,978,pine)
Model(1050,524,.8).barrel()
text(1120,487,'补给柜',34,ink,1)
text(92,583,'放在自己的小人八格内，自动收货。空手右键开柜，指南针右键管理。',31,body,0,'lm',1129)
# Industry
card(658,1170)
clay='#974524';pale='#f8e4cc'
tag(88,687,128,'工业',clay)
text(240,713,'两台装配机共用一柜',41,ink,1)
text(1228,715,'同一高度，紧挨着摆',28,clay,1,'rm')
for x in [240,448,656,864,1072]:
    if x!=1072:line([(x+65,839),(x+146,839)],'#afc2b5',12)
for x,k,title in [(240,'paper','装配机 · 纸'),(448,'shaft','机械主轴'),(656,'hammer','蒸汽锤'),(864,'shaft','机械主轴'),(1072,'rockets','装配机 · 火箭')]:
    m=Model(x,889,1.07)
    if k=='shaft':m.shaft()
    else:m.machine(k)
    text(x,920,title,29,ink,1,'mm')
dotline([(240,958),(240,1010),(555,1010)],'#64927f')
dotline([(1072,958),(1072,1010),(760,1010)],'#64927f')
Model(656,1050,.87).barrel()
text(406,975,'八格内接入',25,pine,1,'mm')
text(909,975,'八格内接入',25,pine,1,'mm')
text(660,1090,'蒸汽锤放煤。用指南针点两台装配机，分别接入同一补给柜。',31,body,0,'mm',1130)
text(660,1132,'甘蔗和火药放柜里，成品自动回柜。给纸设库存上限，省出空格。',30,body,0,'mm',1130)
# Magic
card(1201,1556)
plum='#685099'
tag(88,1230,128,'魔法',plum)
text(240,1257,'搭一座萤火灶',41,ink,1)
text(1228,1259,'灯在柜顶，营火贴着柜子',28,plum,1,'rm')
box(104,1507,480,1516,'#c6d9bd',4)
Model(202,1506,1.37).barrel()
Model(202,1368,.9).lamp()
Model(357,1506,1.2).fire()
for x,y in [(131,1340),(264,1330),(287,1367)]:sparkle(x,y,8,'#c097ef')
for i,t in enumerate(['柜顶放灯笼，用微光杖右键标记。','柜旁同高点燃营火，生鱼或肉放柜里。','指南针右键柜子，点“开启萤火灶”。']):
    y=1346+i*70
    oval(540,y,20,'#eae3f5')
    text(540,y-1,str(i+1),25,plum,2,'mm')
    text(580,y,t,31,body,0,'lm',641)
# Goals
card(1585,1868)
tag(88,1615,128,'扩建',pine)
text(240,1641,'小人名额   3 → 5   ·   顺序不限',40,ink,1)
tag(1029,1616,202,'/wf camp','#e2eee3',pine,29,True)
line([(93,1695),(1228,1695)],'#d4ded1',2)
for y,title,t in [(1747,'安家 +1','柜里收到小人产物  +  钓到鱼或收获杂交作物'),(1814,'远行 +1','连柜装配或萤火灶成功出货  +  击败任一首领')]:
    text(96,y,title,32,pine,1)
    text(307,y,t,32,body,0,'lm',918)
box(0,1905,W,H,green)
text(65,1969,'出门前补齐',39,'#fff9dc',1)
text(1257,1970,'挖矿  32 火把     /     狩猎  32 箭     /     飞行  24 火箭',32,gold,1,'rm',862)
text(67,2043,'用指南针点柜子，按背包差额取货。每套另补到 8 份普通熟食或面包。',30,'#cbeada',0,'lm',1188)
opts.out.parent.mkdir(exist_ok=True,parents=True)
im.resize((W,H),Image.Resampling.LANCZOS).save(opts.out,optimize=True)
print(opts.out.name)
