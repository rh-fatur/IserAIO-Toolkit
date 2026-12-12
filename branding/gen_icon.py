"""Menghasilkan ikon launcher (vector drawable adaptif + SVG + PNG pratinjau). Jalankan dari root proyek."""
import math, os, shutil
from PIL import Image, ImageDraw
cx, cy, R, SW = 54.0, 59.0, 30.0, 5.6
BG="#2B4BFF"; RED="#FF6B6B"; SOFT="#B9C6FF"
def pol(r,a): return (cx+r*math.sin(math.radians(a)), cy-r*math.cos(math.radians(a)))
def f(v): return f"{v:.2f}".rstrip('0').rstrip('.')
def arc(r,a1,a2):
    x1,y1=pol(r,a1); x2,y2=pol(r,a2)
    return f"M{f(x1)},{f(y1)}A{f(r)},{f(r)} 0 {1 if a2-a1>180 else 0} 1 {f(x2)},{f(y2)}"
def needle_pts(a,tip,hw,tail):
    d=(math.sin(math.radians(a)),-math.cos(math.radians(a))); p=(math.cos(math.radians(a)),math.sin(math.radians(a)))
    return [(cx-tail*d[0],cy-tail*d[1]),(cx+hw*p[0],cy+hw*p[1]),(cx+tip*d[0],cy+tip*d[1]),(cx-hw*p[0],cy-hw*p[1])]
def needle(*a):
    p=needle_pts(*a); return "M"+"L".join(f"{f(x)},{f(y)}" for x,y in p)+"Z"
CPU=(48,27,2.6,6.5); GPU=(-58,19.5,1.7,4)
main_arc=arc(R,-120,120); red_arc=arc(R,76,120)
tick_path="".join(f"M{f(pol(R-9,a)[0])},{f(pol(R-9,a)[1])}L{f(pol(R-5.2,a)[0])},{f(pol(R-5.2,a)[1])}" for a in (-60,0,60))
def vd(mono):
    cm="#FFFFFF"; cr=cm if mono else RED; cs=cm if mono else SOFT
    pin="" if mono else f'\n    <path android:fillColor="{BG}" android:pathData="M{f(cx-2.1)},{f(cy)}a2.1,2.1 0 1,0 4.2,0a2.1,2.1 0 1,0 -4.2,0"/>'
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Gauge dua jarum: CPU (putih, tebal) dan GPU (lembut, tipis). Sumber: branding/gen_icon.py -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="{main_arc}" android:strokeColor="{cm}" android:strokeWidth="{SW}"
        android:strokeLineCap="round" android:fillColor="#00000000"/>
    <path android:pathData="{red_arc}" android:strokeColor="{cr}" android:strokeWidth="{SW}"
        android:strokeLineCap="round" android:fillColor="#00000000"/>
    <path android:pathData="{tick_path}" android:strokeColor="{cm}" android:strokeAlpha="0.75" android:strokeWidth="2.2"
        android:strokeLineCap="round" android:fillColor="#00000000"/>
    <path android:fillColor="{cs}" android:pathData="{needle(*GPU)}"/>
    <path android:fillColor="{cm}" android:pathData="{needle(*CPU)}"/>
    <path android:fillColor="{cm}" android:pathData="M{f(cx-5)},{f(cy)}a5,5 0 1,0 10,0a5,5 0 1,0 -10,0"/>{pin}
</vector>
'''
res="app/src/main/res"
open(f"{res}/drawable/ic_launcher_foreground.xml","w").write(vd(False))
open(f"{res}/drawable/ic_launcher_monochrome.xml","w").write(vd(True))
def svg(shape):
    clip='<rect width="108" height="108" rx="24" fill="%s"/>'%BG if shape=="square" else '<circle cx="54" cy="54" r="54" fill="%s"/>'%BG
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 108 108">
  {clip}
  <g fill="none" stroke-linecap="round">
    <path d="{main_arc}" stroke="#fff" stroke-width="{SW}"/>
    <path d="{red_arc}" stroke="{RED}" stroke-width="{SW}"/>
    <path d="{tick_path}" stroke="#fff" stroke-opacity=".75" stroke-width="2.2"/>
  </g>
  <path d="{needle(*GPU)}" fill="{SOFT}"/><path d="{needle(*CPU)}" fill="#fff"/>
  <circle cx="{cx}" cy="{cy}" r="5" fill="#fff"/><circle cx="{cx}" cy="{cy}" r="2.1" fill="{BG}"/>
</svg>'''
open("branding/icon.svg","w").write(svg("square")); open("branding/icon_round.svg","w").write(svg("circle"))

# PNG (PIL)
S=1024; k=S/108
hexc=lambda h:tuple(int(h[i:i+2],16) for i in (1,3,5))
def render(mask):
    img=Image.new("RGBA",(S,S),(0,0,0,0)); d=ImageDraw.Draw(img)
    if mask=="square": d.rounded_rectangle((0,0,S,S),radius=24*k,fill=hexc(BG))
    else: d.ellipse((0,0,S,S),fill=hexc(BG))
    def arcd(a1,a2,col):
        n=int((a2-a1)*2)
        pts=[pol(R,a1+(a2-a1)*i/n) for i in range(n+1)]
        d.line([(x*k,y*k) for x,y in pts],fill=col,width=int(SW*k),joint="curve")
        for a in (a1,a2):
            x,y=pol(R,a); r=SW*k/2; d.ellipse((x*k-r,y*k-r,x*k+r,y*k+r),fill=col)
    arcd(-120,120,(255,255,255)); arcd(76,120,hexc(RED))
    for a in (-60,0,60):
        x1,y1=pol(R-9,a); x2,y2=pol(R-5.2,a)
        d.line((x1*k,y1*k,x2*k,y2*k),fill=(255,255,255,190),width=int(2.2*k))
    d.polygon([(x*k,y*k) for x,y in needle_pts(*GPU)],fill=hexc(SOFT))
    d.polygon([(x*k,y*k) for x,y in needle_pts(*CPU)],fill=(255,255,255))
    for r,c in ((5,(255,255,255)),(2.1,hexc(BG))): d.ellipse(((cx-r)*k,(cy-r)*k,(cx+r)*k,(cy+r)*k),fill=c)
    return img
sq=render("square"); sq.resize((512,512),Image.LANCZOS).save("branding/icon_512.png")
rd=render("circle")
cv=Image.new("RGBA",(760,260),(0xDD,0xE2,0xE8,255))
def put(im,sz,x,y): t=im.resize((sz,sz),Image.LANCZOS); cv.paste(t,(x,y),t)
put(sq,192,30,34); put(rd,120,260,70); put(sq,64,420,98); put(sq,40,510,110); put(sq,24,580,118)
cv.save("branding/preview.png")
