package com.lauraapps.quranamharic;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.Random;

/** Geometry is drawn in logical units, independent of screen density. */
final class Art extends Drawable {
    static final int SKY=0, SEAL=1, MOON=2, SUN=3, INFO=4, SEARCH=5, BACK=6, SAVE=7, SAVED=8, NEXT=9, CLOSE=10;
    private final int type,ink;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    Art(int kind,int tint){type=kind;ink=tint;p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);}
    public void setAlpha(int a){p.setAlpha(a);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    void fill(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    void stroke(int c,float w){p.setColor(c);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);}
    Path star(float x,float y,float radius,int points,float inner){
        Path s=new Path();
        for(int i=0;i<points*2;i++){
            double a=i*Math.PI/points-Math.PI/2;float r=i%2==0?radius:radius*inner;
            float u=x+r*(float)Math.cos(a),v=y+r*(float)Math.sin(a);
            if(i==0)s.moveTo(u,v);else s.lineTo(u,v);
        }
        s.close();return s;
    }
    void crescent(Canvas c,float x,float y,float r){
        Path a=new Path(),b=new Path();
        a.addCircle(x,y,r,Path.Direction.CW);b.addCircle(x+r*.46f,y-r*.4f,r*.93f,Path.Direction.CW);
        a.op(b,Path.Op.DIFFERENCE);c.drawPath(a,p);
    }
    void tower(Canvas c,float x,float y,float scale,int color){
        c.save();c.translate(x,y);c.scale(scale,scale);
        fill(color);c.drawRect(-3,0,3,160,p);c.drawRect(-4,13,4,18,p);
        Path cap=new Path();cap.moveTo(-4,0);cap.lineTo(0,-12);cap.lineTo(4,0);cap.close();c.drawPath(cap,p);
        fill(0xffffdc91);c.drawCircle(0,-12,1,p);
        for(int i=-1;i<=1;i++)c.drawRoundRect(i*1.8f-.44f,3,i*1.8f+.44f,9,.4f,.4f,p);
        c.drawRect(-5,12,5,13,p);c.drawRect(-4,22,4,23,p);c.restore();
    }
    void dome(Canvas c,float x,float y,float r,int color){
        c.save();c.translate(x,y);c.scale(r,r);
        Path d=new Path();d.moveTo(-.87f,0);d.cubicTo(-1.31f,-.74f,-.42f,-.91f,0,-1.38f);
        d.cubicTo(.42f,-.91f,1.31f,-.74f,.87f,0);d.close();
        fill(color);c.drawPath(d,p);c.drawRect(-.94f,0,.94f,6,p);
        stroke(0x99f7d589,.035f);c.drawPath(d,p);c.drawLine(0,-1.35f,0,-1.63f,p);
        for(int k=-2;k<=2;k++){
            float a=k*.28f;Path rib=new Path();rib.moveTo(a,0);rib.quadTo(a*1.32f,-.78f,0,-1.36f);c.drawPath(rib,p);
        }
        fill(0xffffdfa2);c.drawCircle(0,-1.63f,.055f,p);c.drawRect(-1,0,1,.07f,p);
        for(int i=-2;i<=2;i++)c.drawRoundRect(i*.34f-.08f,.25f,i*.34f+.08f,.68f,.08f,.08f,p);
        c.restore();
    }
    void scene(Canvas c,float w,float h){
        fill(Color.WHITE);
        p.setShader(new LinearGradient(0,0,w,h,0xff023e36,0xff108072,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
        p.setShader(null);
        float u=Math.min(w/320f,h/138f);
        c.translate(w,h);c.scale(u,u);
        p.setShader(new RadialGradient(-61,-48,101,new int[]{0xffe8c57b,0xff499e86,0x00005249},null,Shader.TileMode.CLAMP));
        c.drawCircle(-61,-48,101,p);p.setShader(null);
        Random rng=new Random(142);
        for(int i=0;i<56;i++){float x=-155*rng.nextFloat(),y=-48-94*rng.nextFloat();fill(0xbaffedb7);c.drawCircle(x,y,.24f+rng.nextFloat()*.55f,p);}
        fill(0xfffee4a3);crescent(c,-62,-112,13);c.drawPath(star(-50,-117,4,4,.3f),p);
        c.drawPath(star(-112,-73,3,4,.3f),p);
        for(int i=0;i<3;i++){
            fill(new int[]{0x7045a48d,0x99408574,0xff105c54}[i]);
            Path hills=new Path();hills.moveTo(-175,0);
            for(int k=-175;k<=0;k++)hills.lineTo(k,(float)(-24+i*8+Math.sin(k*.085+i*2)*8+.13*k));
            hills.lineTo(0,0);hills.close();c.drawPath(hills,p);
        }
        tower(c,-27,-89,.97f,0xff105549);tower(c,-102,-65,.72f,0xff185b4f);
        dome(c,-15,-29,14,0xff145649);dome(c,-88,-27,15,0xff135449);
        dome(c,-57,-42,25,0xff08463e);tower(c,-123,-42,.54f,0xff0b4c42);
        fill(0xff053a35);c.drawRect(-111,-13,1,1,p);
        for(int i=-104;i<0;i+=10){fill(0xffc79756);c.drawRoundRect(i,-10,i+4,3,2,2,p);}
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();c.save();c.translate(b.left,b.top);
        if(type==SKY){scene(c,b.width(),b.height());c.restore();return;}
        float unit=Math.min(b.width(),b.height())/24f;c.translate(b.width()/2f,b.height()/2f);c.scale(unit,unit);c.translate(-12,-12);
        stroke(ink,1.8f);
        switch(type){
            case SEAL:
                Path seal=star(12,12,11,8,.77f);fill(ink);c.drawPath(seal,p);stroke(0xffc4a25e,.56f);c.drawPath(seal,p);break;
            case MOON: crescent(c,12,12,9);fill(ink);c.drawPath(star(17,6,3.6f,4,.3f),p);break;
            case SUN:c.drawCircle(12,12,4,p);for(int i=0;i<8;i++){c.drawLine(12,2,12,4,p);c.rotate(45,12,12);}break;
            case INFO:c.drawCircle(12,12,9,p);c.drawLine(12,11,12,16,p);fill(ink);c.drawCircle(12,7.5f,1.15f,p);break;
            case SEARCH:c.drawCircle(10,10,7,p);c.drawLine(15,15,21,21,p);break;
            case CLOSE:c.drawLine(6,6,18,18,p);c.drawLine(18,6,6,18,p);break;
            case SAVE:case SAVED:
                Path tag=new Path();tag.moveTo(5,21);tag.lineTo(5,5);tag.quadTo(5,3,7,3);tag.lineTo(17,3);tag.quadTo(19,3,19,5);tag.lineTo(19,21);tag.lineTo(12,16);tag.close();
                if(type==SAVED)fill(ink);c.drawPath(tag,p);break;
            default:
                if(type==NEXT)c.rotate(180,12,12);
                c.drawLine(4,12,20,12,p);c.drawLine(4,12,11,5,p);c.drawLine(4,12,11,19,p);
        }
        c.restore();
    }
}
