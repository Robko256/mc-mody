from PIL import Image,ImageDraw,ImageFont
E='/mnt/project-files/elite/'
F=lambda s:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',s)
def lab(d,x,y,t,s=34):d.text((x,y),t,font=F(s),fill='#f6efe0',stroke_width=4,stroke_fill='#0b0910',anchor='mm')
def fit(p,w,h,cy=.5):
    a=Image.open(p).convert('RGB');k=max(w/a.width,h/a.height);a=a.resize((round(a.width*k),round(a.height*k)),Image.LANCZOS);x=(a.width-w)//2;y=int((a.height-h)*cy);return a.crop((x,y,x+w,y+h))
def lineup():
    a=Image.open('out/e_rad_f.jpg').convert('RGB');b=Image.open('out/e_veci_f.jpg').convert('RGB');a=a.crop((0,0,1800,830));b=b.crop((0,60,1800,600));o=Image.new('RGB',(1800,1385),'#0b0910');o.paste(a,(0,0));o.paste(b,(0,845));o.save('novy-styl.jpg',quality=90)
Image.open(E+'nekromant/img/hero_a.jpg').convert('RGB').crop((860,120,1480,798)).save('nekro_old.jpg')
lineup()
R=[('Nekromant','nekro_old.jpg','e_nekro_a'),('Dimenzionista','dimenzionista/img/post.jpg','e_dimen_d'),('Prízrak','prizrak/img/post.jpg','e_prizrak_f'),('Architekt mysle','architekt/img/post.jpg','e_architekt_b'),('Sudca','sudca/img/post.jpg','e_sudca_p'),('Supreme','supreme/supreme-na-dvore.jpg','e_supreme_p')]
W,H=430,470;N=int(H*900/800)
def pair(i):
    n,a,b=R[i];o=Image.new('RGB',(W+N+10,H+0),'#0b0910');o.paste(fit(a if a=='nekro_old.jpg' else E+a,W,H,.35),(0,0));o.paste(fit(f'out/{b}.jpg',N,H),(W,0));d=ImageDraw.Draw(o);lab(d,W//2,H-28,'starý',26);lab(d,W+N//2,H-28,'nový',26);lab(d,(W+N)//2,30,n);return o
P=[pair(i) for i in range(6)];w=P[0].width;o=Image.new('RGB',(w*2+10,H*3+40),'#0b0910')
for i,p in enumerate(P):o.paste(p,(i%2*(w+10),i//2*(H+20)))
o.save('stary-novy.jpg',quality=90);print(o.size)
