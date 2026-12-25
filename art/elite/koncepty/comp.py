import sys
from PIL import Image,ImageFilter,ImageChops,ImageDraw
for n in sys.argv[1:]:
    a=Image.open(f'out/{n}.png').convert('RGB');g=Image.open(f'out/{n}_g.jpg').convert('RGB');w,h=a.size
    q=g.resize((w//4,h//4),Image.BOX);s=max(1,w/1600)
    for r,k in((3,.75),(11,.65),(34,.5)):
        b=q.filter(ImageFilter.GaussianBlur(r*s)).resize((w,h),Image.BILINEAR).point(lambda v,k=k:int(v*k));a=ImageChops.screen(a,b)
    m=Image.new('L',(64,36),0);ImageDraw.Draw(m).ellipse((-8,-7,72,43),fill=255);m=m.filter(ImageFilter.GaussianBlur(9)).resize((w,h),Image.BICUBIC).point(lambda v:150+v*105//255)
    a=ImageChops.multiply(a,Image.merge('RGB',(m,m,m)));a.save(f'out/{n}.jpg',quality=88)
