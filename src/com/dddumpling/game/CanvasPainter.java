package com.dddumpling.game;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** {@link Painter} backed by an Android {@link Canvas}. */
final class CanvasPainter implements Painter, ArtStamp {

    private final Paint gradientFill = new Paint(Paint.DITHER_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint type = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Typeface regular;
    private final Typeface heavy;

    private float[] segmentBuffer=new float[128];
    private Canvas canvas;
    private CanvasArtStamps artStamps;
    private CanvasForestStamps forestStamps;
    private CanvasSwampGrass swampGrass;
    private CanvasSwampLayers swampLayers;
    boolean cacheSwampScene=true,offscreenGrass;
    private CanvasSlimeStamps slimeStamps;
    private CanvasCrystalStamps crystalStamps;
    private CanvasReefStamps reefStamps;
    private CanvasWaterStamps waterStamps;
    private final float[] monoValues=new float[20];
    private float priorMono=-1;
    private android.graphics.ColorMatrixColorFilter monoFilter;
    private android.graphics.ColorFilter monoFilter(float amount) {
        if(amount==0)return null;
        if(amount!=priorMono) {
            MonochromePainter.matrix(monoValues,amount);
            monoFilter=new android.graphics.ColorMatrixColorFilter(monoValues);priorMono=amount;
        }
        return monoFilter;
    }
    boolean cacheArt=true;
    public ArtStamp stamps() {return cacheArt && canvas!=null && (canvas.isHardwareAccelerated() || offscreenGrass)?this:null;}
    void warmArt() {
        if(artStamps==null)artStamps=new CanvasArtStamps();
        artStamps.warm();
        if(forestStamps==null)forestStamps=new CanvasForestStamps();
        forestStamps.warm();
        if(swampGrass==null)swampGrass=new CanvasSwampGrass();
        swampGrass.warm();
        if(slimeStamps==null)slimeStamps=new CanvasSlimeStamps();
        slimeStamps.warm();
        if(crystalStamps==null)crystalStamps=new CanvasCrystalStamps();
        crystalStamps.warm();
    }
    public boolean stamp(int art,float x,float y,float w,float h,float angle,int tint,float amount) {
        return greenStamp(art,x,y,w,h,angle,tint,amount,0);
    }
    public boolean greenStamp(int art,float x,float y,float w,float h,float angle,int tint,float amount,float phase) {
        if(stamps()==null || art<0 || art>=ArtStamp.COUNT)return false;
        if(artStamps==null)artStamps=new CanvasArtStamps();
        artStamps.draw(canvas,art,x,y,w,h,angle,tint,amount,phase);return true;
    }

    public boolean waterBand(float[] xy,float radius,int alpha) {
        return waterBand(xy,radius,alpha,0);
    }
    public boolean waterBand(float[] xy,float radius,int alpha,float mono) {
        if(stamps()==null || xy==null || xy.length<4 || (xy.length&1)!=0 || radius<=0)return false;
        if(waterStamps==null)waterStamps=new CanvasWaterStamps();
        waterStamps.band(canvas,xy,radius,alpha,monoFilter(mono));return true;
    }
    public boolean waterGlow(float x,float y,float rx,float ry,int alpha) {
        return waterGlow(x,y,rx,ry,alpha,0);
    }
    public boolean waterGlow(float x,float y,float rx,float ry,int alpha,float mono) {
        if(stamps()==null || rx<=0 || ry<=0)return false;
        if(waterStamps==null)waterStamps=new CanvasWaterStamps();
        waterStamps.glow(canvas,x,y,rx,ry,alpha,monoFilter(mono));return true;
    }
    public boolean reefVista(int art,float x,float y,float w,float h,int alpha) {
        return reefVista(art,x,y,w,h,alpha,0);
    }
    public boolean reefVista(int art,float x,float y,float w,float h,int alpha,float mono) {
        if(stamps()==null || art<0 || art>=UnderwaterVista.COUNT || w<=0 || h<=0)return false;
        if(reefStamps==null)reefStamps=new CanvasReefStamps();
        reefStamps.vista(canvas,art,x,y,w,h,alpha,monoFilter(mono));return true;
    }
    private final android.graphics.ColorMatrixColorFilter[] shadeFilters=new android.graphics.ColorMatrixColorFilter[65];
    private float shadeMono=-1;
    public boolean reefVistaShaded(int art,float x,float y,float w,float h,int alpha,float shade,float mono) {
        if(stamps()==null || art<0 || art>=UnderwaterVista.COUNT || w<=0 || h<=0)return false;
        if(reefStamps==null)reefStamps=new CanvasReefStamps();
        int level=Math.max(0,Math.min(64,Math.round(shade*64)));
        if(shadeMono!=mono){java.util.Arrays.fill(shadeFilters,null);shadeMono=mono;}
        if(shadeFilters[level]==null) {
            float[] values=new float[20];MonochromePainter.matrix(values,mono);
            float clarity=level/64f;
            for(int i=0;i<15;i++)values[i]*=clarity;
            int water=UnderwaterVista.waterColor(mono);
            values[4]=((water>>>16)&255)*(1-clarity);
            values[9]=((water>>>8)&255)*(1-clarity);
            values[14]=(water&255)*(1-clarity);
            shadeFilters[level]=new android.graphics.ColorMatrixColorFilter(values);
        }
        reefStamps.vista(canvas,art,x,y,w,h,alpha,shadeFilters[level]);return true;
    }
    public boolean reefRock(int art,float x,float y,float w,float h,int alpha) {
        return reefRock(art,x,y,w,h,alpha,0);
    }
    public boolean reefRock(int art,float x,float y,float w,float h,int alpha,float mono) {
        if(stamps()==null || art<0 || art>=Underwater.ROCK_COUNT || w<=0 || h<=0)return false;
        if(reefStamps==null)reefStamps=new CanvasReefStamps();
        reefStamps.draw(canvas,art,x,y,w,h,alpha,monoFilter(mono));return true;
    }
    public boolean crystal(int layer,float x,float y,float w,float h,int alpha) {
        return crystal(layer,x,y,w,h,alpha,0);
    }
    public boolean crystal(int layer,float x,float y,float w,float h,int alpha,float mono) {
        if(stamps()==null || !CrystalArena.validArt(layer))return false;
        if(crystalStamps==null)crystalStamps=new CanvasCrystalStamps();
        crystalStamps.draw(canvas,layer,x,y,w,h,alpha,monoFilter(mono));return true;
    }
    public boolean basin(int art,float x,float y,float w,float h,int alpha) {
        if(stamps()==null || art<0 || art>=SlimeBasinArt.COUNT)return false;
        if(slimeStamps==null)slimeStamps=new CanvasSlimeStamps();
        slimeStamps.draw(canvas,art,x,y,w,h,alpha);return true;
    }
    public boolean basinMesh(int art,float x,float y,float w,float h,float[] offsets,int alpha) {
        if(stamps()==null || SlimeBasinArt.side(art)<0
                || offsets==null || offsets.length!=SlimeBanks.ROWS+1)return false;
        if(slimeStamps==null)slimeStamps=new CanvasSlimeStamps();
        slimeStamps.mesh(canvas,art,x,y,w,h,offsets,alpha);return true;
    }
    public boolean swampLayer(int art,float w,float h,float deck,float shift,int alpha,float mono) {
        if(stamps()==null || !cacheSwampScene || offscreenGrass || art<0 || art>=SwampLayers.COUNT)return false;
        if(swampLayers==null)swampLayers=new CanvasSwampLayers();
        swampLayers.draw(canvas,art,w,h,deck,shift,alpha,monoFilter(mono));return true;
    }
    public boolean swampGrass(int art,float x,float y,float r,float sway,int alpha,float mono) {
        if(stamps()==null || art<0 || art>=SwampGrass.COUNT || r<=0)return false;
        if(swampGrass==null)swampGrass=new CanvasSwampGrass();
        swampGrass.draw(canvas,art,x,y,r,sway,alpha,monoFilter(mono));return true;
    }
    public boolean forest(int art,float x,float y,float r,float lean,int color,int alpha) {
        if(stamps()==null || art<0 || art>=CanvasForestStamps.COUNT)return false;
        if(forestStamps==null)forestStamps=new CanvasForestStamps();
        forestStamps.draw(canvas,art,x,y,r,lean,color,alpha);return true;
    }

    /**
     * @param face the game face, or null to fall back to the platform sans-serif.
     *     Bungee already has heavy strokes; use its original weight for both text styles.
     */
    CanvasPainter(Typeface face) {
        regular = face != null ? face : Typeface.create("sans-serif-medium", Typeface.NORMAL);
        heavy = face != null ? face
                : Typeface.create("sans-serif", Typeface.BOLD);
        init();
    }

    CanvasPainter() {
        this(null);
    }

    private void init() {
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        type.setLetterSpacing(0f);
    }

    void bind(Canvas c) {
        this.canvas = c;
    }

    private void build(float[] pts) {
        path.reset();
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
        path.close();
    }

    @Override public void fillPoly(float[] pts, int color) {
        if (pts == null) return;
        build(pts);
        fill.setColor(color);
        canvas.drawPath(path, fill);
    }

    @Override public void fillContours(float[][] contours, int color) {
        if (contours == null) return;
        path.reset();
        path.setFillType(Path.FillType.EVEN_ODD);
        for (float[] pts : contours) {
            if (pts == null || pts.length < 6) continue;
            path.moveTo(pts[0], pts[1]);
            for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
            path.close();
        }
        fill.setColor(color);
        canvas.drawPath(path, fill);
        path.setFillType(Path.FillType.WINDING);
    }

    @Override public void strokePoly(float[] pts, int color, float width) {
        if (pts == null) return;
        build(pts);
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        canvas.drawPath(path, stroke);
    }

    @Override public void fillCircle(float cx, float cy, float r, int color) {
        fill.setColor(color);
        canvas.drawCircle(cx, cy, r, fill);
    }

    @Override public void strokeCircle(float cx, float cy, float r, int color, float width) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        canvas.drawCircle(cx, cy, r, stroke);
    }

    @Override public void arc(float cx, float cy, float rx, float ry, float start, float sweep,
            int color, float width) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        canvas.drawArc(new RectF(cx - rx, cy - ry, cx + rx, cy + ry), start, sweep, false, stroke);
    }

    @Override public void fillEllipse(float cx, float cy, float rx, float ry, int color) {
        fill.setColor(color);
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fill);
    }

    @Override public void fastPolyline(float[] pts,int color,float width) {
        if(pts==null || pts.length<4)return;
        int count=(pts.length/2-1)*4;
        if(segmentBuffer.length<count)segmentBuffer=new float[count];
        for(int i=0,j=0;i<pts.length-2;i+=2,j+=4) {
            segmentBuffer[j]=pts[i];segmentBuffer[j+1]=pts[i+1];
            segmentBuffer[j+2]=pts[i+2];segmentBuffer[j+3]=pts[i+3];
        }
        stroke.setColor(color);stroke.setStrokeWidth(width);
        canvas.drawLines(segmentBuffer,0,count,stroke);
    }

    @Override public void polyline(float[] pts, int color, float width) {
        if (pts == null || pts.length < 4) return;
        path.reset();
        path.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        canvas.drawPath(path, stroke);
    }

    public boolean gradients(){return true;}
    public boolean linearGradient(float[] polygon,float x0,float y0,float x1,float y1,int[] colors,float[] stops) {
        if(polygon.length<6 || (x0==x1 && y0==y1))return false;
        build(polygon);gradientFill.setAntiAlias(true);
        gradientFill.setShader(new android.graphics.LinearGradient(x0,y0,x1,y1,colors,stops,android.graphics.Shader.TileMode.CLAMP));
        canvas.drawPath(path,gradientFill);gradientFill.setShader(null);return true;
    }
    public boolean radialGradient(float x,float y,float rx,float ry,int[] colors,float[] stops) {
        if(rx<=0 || ry<=0)return false;
        canvas.save();canvas.translate(x,y);canvas.scale(rx,ry);
        gradientFill.setAntiAlias(true);
        gradientFill.setShader(new android.graphics.RadialGradient(0,0,1,colors,stops,android.graphics.Shader.TileMode.CLAMP));
        canvas.drawCircle(0,0,1,gradientFill);gradientFill.setShader(null);canvas.restore();return true;
    }
    public boolean capsuleGradient(float x,float top,float bottom,float radius,int[] colors,float[] stops) {
        if(radius<=0 || bottom<top)return false;
        Gradients.capsulePieces(this,x,top,bottom,radius,colors,stops);return true;
    }

    @Override public void verticalGradient(float l,float t,float r,float b,int[] colors,float[] stops) {
        if(b<=t)return;
        gradientFill.setAntiAlias(false);
        gradientFill.setShader(new android.graphics.LinearGradient(0,t,0,b,colors,stops,android.graphics.Shader.TileMode.CLAMP));
        canvas.drawRect(l,t,r,b,gradientFill);
        gradientFill.setShader(null);
    }

    @Override public void fillRect(float l, float t, float r, float b, int color) {
        fill.setColor(color);
        canvas.drawRect(l, t, r, b, fill);
    }

    @Override public void line(float x1, float y1, float x2, float y2, int color, float width) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        canvas.drawLine(x1, y1, x2, y2, stroke);
    }

    @Override public void text(String s, float x, float y, float size, int color, int align,
            boolean bold) {
        String original=s;s=Localization.text(s);size=Localization.size(original,s,size);
        literalText(s,x,y,size,color,align,bold);
    }

    @Override public void literalText(String s,float x,float y,float size,int color,int align,boolean bold) {
        if (s == null || s.isEmpty() || (color >>> 24) == 0) return;
        type.setTypeface(Localization.hasCjk(s)?Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL):(bold ? heavy : regular));
        type.setTextSize(size);
        type.setColor(color);
        type.setTextAlign(align == LEFT ? Paint.Align.LEFT
                : align == RIGHT ? Paint.Align.RIGHT : Paint.Align.CENTER);
        canvas.drawText(s, x, y, type);
    }

    @Override public void clipRect(float l, float t, float r, float b) {
        canvas.clipRect(l, t, r, b);
    }

    @Override public void clipOutCircle(float cx, float cy, float radius) {
        Path mask = new Path();
        mask.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(mask, android.graphics.Region.Op.DIFFERENCE);
    }

    @Override public void save() {
        canvas.save();
    }

    @Override public void restore() {
        canvas.restore();
    }

    @Override public void translate(float dx, float dy) {
        canvas.translate(dx, dy);
    }
    @Override public void halfTurn(float w,float h) { canvas.rotate(180f,w*.5f,h*.5f); }
}
