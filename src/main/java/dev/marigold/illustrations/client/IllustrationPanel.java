package dev.marigold.illustrations.client;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.marigold.illustrations.*;
import io.github.mortuusars.scholar.client.util.FileDialogs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

final class IllustrationPanel {
    private static final int[] COLORS={0xFF222222,0xFFFFFFFF,0xFF777777,0xFF663322,
            0xFFAA3333,0xFFFF8844,0xFFFFCC55,0xFFEEBB99,0xFF336633,0xFF77AA55,
            0xFF33AAAA,0xFF3366BB,0xFF663399,0xFFBB66AA,0xFFDD99BB,0xFFCCAA77};
    private static final int MAX_SIZE=16;
    private static final int MARGIN=6, PADDING=8, SIDEBAR_WIDTH=138;
    private static final int PAPER_WIDTH=114, PAPER_HEIGHT=128;
    private static final int PAGE_HEADER_HEIGHT=12, STATUS_HEIGHT=40, CONTROL_HEIGHT=16, ROW_HEIGHT=18;
    private static final int DRAW_TOOLS_HEIGHT=130, OPTIONS_HEIGHT=166, PLACEMENT_HEIGHT=52;
    private static final int BACKDROP=0xCC17120F;
    private static final int TEXT=0xFFF9E9CB, MUTED_TEXT=0xFFE1C6A0, ACCENT=0xFFF4D28E;
    private static final int HANDLE_COLOR=0xFF55CCFF, HANDLE_HIT_RADIUS=5;
    private static int brushSize=1,eraserSize=4;
    private record Control(String text,int x,int y,int w,boolean selected,boolean enabled,Runnable action){
        boolean contains(double mx,double my){
            return mx>=x&&mx<x+w&&my>=y&&my<y+CONTROL_HEIGHT;
        }
    }
    private record ImageDrag(int horizontal,int vertical,double mouseX,double mouseY,PageAsset.Rect initial){}
    private final ClientIntegration.Context context;
    private final int page;
    private PixelCanvas canvas;
    private final PageHistory history=new PageHistory();
    private List<PageAsset.Layer> layers=List.of(),originalLayers=List.of();
    private int selectedImage=-1;
    private int[] originalDrawing;
    private boolean aboveText;
    private java.util.List<net.minecraft.util.FormattedCharSequence> textLines=java.util.List.of();
    private boolean ready,loaded,dirty,eraser,stroke,busy,saving,discardConfirmed;
    private boolean pendingHq,movingExisting,optionsOpen;
    private int color=COLORS[0],lastX,lastY;
    private boolean sizing;
    private String message="Opening book session...";
    private final List<Control> controls=new ArrayList<>();
    private int canvasX,canvasY;
    private float canvasScale;
    private int sidebarX,sliderY,paletteY;
    private BufferedImage imported;
    private PageAsset.Source pendingSource;
    private int layerX,layerY,layerW,layerH;
    private ImageDrag imageDrag;
    private ResourceLocation previewId;
    private final Map<PageAsset.Source,ResourceLocation> imagePreviews=new IdentityHashMap<>();
    private int nextImagePreview;
    private boolean showSelectedImage;
    private boolean previewDirty=true;
    IllustrationPanel(ClientIntegration.Context context,int page){this.context=context;this.page=page;}
    void ready(){ready=true;message="";}
    void error(String text){saving=false;busy=false;message=text;}
    void progress(int bytes,int total){message="Uploading artwork: "+(bytes*100L/total)+"%";}
    private void load(){
        if(!ready||loaded)return;
        var artwork=Artwork.read(context.book());aboveText=artwork.isAboveText(page);
        var content=context.book().get(net.minecraft.core.component.DataComponents.WRITABLE_BOOK_CONTENT);
        String text=content==null?"":content.getPages(Minecraft.getInstance().isTextFilteringEnabled()).skip(page).findFirst().orElse("");
        textLines=Minecraft.getInstance().font.split(net.minecraft.network.chat.Component.literal(text),114);
        String hash=artwork.pages().get(page);
        if(hash==null){canvas=new PixelCanvas(new int[RasterCodec.PIXELS]);originalDrawing=canvas.pixels();loaded=true;return;}
        ClientAssets.Image image=ClientIntegration.image(context,hash);
        if(image!=null){canvas=new PixelCanvas(image.asset().drawing());layers=image.asset().layers();
            selectedImage=layers.size()-1;originalDrawing=canvas.pixels();originalLayers=layers;loaded=true;
            message="";
        }else message=ClientIntegration.missing(hash)?"Artwork unavailable; cancel and restore server assets.":"Loading artwork...";
    }
    void render(GuiGraphics g,int mouseX,int mouseY){
        Minecraft mc=Minecraft.getInstance();
        if(!mc.isWindowActive())release();
        load();
        int width=context.screen.width,height=context.screen.height;
        int pageStart=MARGIN+SIDEBAR_WIDTH+3*PADDING;
        float centeredWidth=width-2*pageStart;
        float centeredHeight=height-2*(PAGE_HEADER_HEIGHT+1);
        canvasScale=Math.max(1,Math.min(centeredWidth/PAPER_WIDTH,centeredHeight/PAPER_HEIGHT));
        int toolsHeight=isPositioning()?PLACEMENT_HEIGHT+(imported!=null?ROW_HEIGHT:0):
                (optionsOpen?OPTIONS_HEIGHT:DRAW_TOOLS_HEIGHT)+(layers.size()>1?ROW_HEIGHT:0);
        int toolsY=Math.max(2,Math.min((height-toolsHeight)/2,height-toolsHeight-STATUS_HEIGHT));
        canvasX=Math.max(pageStart,Math.round((width-PAPER_WIDTH*canvasScale)/2));
        canvasY=Math.round((height-PAPER_HEIGHT*canvasScale)/2);
        sidebarX=canvasX-SIDEBAR_WIDTH-2*PADDING;

        g.fill(0,0,width,height,BACKDROP);
        String title="Illustrate page "+(page+1);
        g.drawString(mc.font,title,canvasX,canvasY-PAGE_HEADER_HEIGHT+2,TEXT,true);

        controls.clear();
        showSelectedImage=false;
        String status=busy?"Choosing / reading PNG...":saving&&context.upload==null?"Preparing / saving artwork...":message;
        if(isPositioning())renderPlacementTools(g,toolsY);
        else renderTools(g,mouseX,mouseY,toolsY);
        for(Control c:controls){
            renderControl(g,c,mouseX,mouseY);
        }
        renderCanvas(g,mouseX,mouseY);
        if(!status.isEmpty()){
            var lines=mc.font.split(net.minecraft.network.chat.Component.literal(status),SIDEBAR_WIDTH);
            for(int i=0;i<Math.min(lines.size(),4);i++){
                g.drawString(mc.font,lines.get(i),sidebarX,toolsY+toolsHeight+3+i*9,MUTED_TEXT,true);
            }
        }
    }
    private void renderTools(GuiGraphics g,int mouseX,int mouseY,int y){
        int x=sidebarX;
        control("Brush",x,y,67,!eraser,()->{eraser=false;message="";});
        control("Eraser",x+71,y,67,eraser,()->{
            eraser=true;message=layers.isEmpty()?"":"The eraser affects drawn strokes.";
        });
        y+=ROW_HEIGHT;
        sliderY=y;
        String sizeLabel=(eraser?"Eraser ":"Size ")+toolSize()+" px";
        g.drawString(Minecraft.getInstance().font,sizeLabel,x,y+4,TEXT,true);
        int trackX=sliderStart(),trackEnd=sliderEnd();
        int thumbX=trackX+(trackEnd-trackX)*(toolSize()-1)/(MAX_SIZE-1);
        g.fill(trackX,y+7,trackEnd+1,y+9,0xFF745D49);
        g.fill(trackX,y+7,thumbX+1,y+9,0xFFC69963);
        g.fill(thumbX-2,y+3,thumbX+3,y+13,overSizeSlider(mouseX,mouseY)||sizing?0xFFFFE6B1:ACCENT);
        y+=ROW_HEIGHT;
        paletteY=y;
        for(int i=0;i<COLORS.length;i++){
            int cx=x+(i%8)*17,cy=y+(i/8)*12,c=COLORS[i];
            g.fill(cx,cy,cx+14,cy+9,c);
            if(!eraser&&color==c)g.renderOutline(cx-1,cy-1,16,11,ACCENT);
        }
        y+=24;
        control("Undo",x,y,67,false,history.canUndo(),()->restore(history.undo(canvas.pixels(),layers,aboveText)));
        control("Redo",x+71,y,67,false,history.canRedo(),()->restore(history.redo(canvas.pixels(),layers,aboveText)));y+=ROW_HEIGHT;
        control("Import PNG",x,y,layers.isEmpty()?SIDEBAR_WIDTH:67,this::importPng);
        if(!layers.isEmpty())control("Edit PNG",x+71,y,67,this::moveImage);
        y+=ROW_HEIGHT;
        if(layers.size()>1){
            control("PNG "+(selectedImage+1)+" of "+layers.size(),x,y,SIDEBAR_WIDTH,
                    ()->{selectedImage=(selectedImage+1)%layers.size();message="";});
            showSelectedImage=optionsOpen||controls.getLast().contains(mouseX,mouseY);
            y+=ROW_HEIGHT;
        }
        control("Save",x,y,67,true,this::save);
        control(discardConfirmed?"Discard?":"Cancel",x+71,y,67,this::cancel);y+=ROW_HEIGHT;
        control(optionsOpen?"Close Options":"Options",x,y,SIDEBAR_WIDTH,optionsOpen,()->optionsOpen=!optionsOpen);
        if(!optionsOpen)return;
        y+=ROW_HEIGHT;
        control(aboveText?"Artwork: Above text":"Artwork: Below text",x,y,SIDEBAR_WIDTH,()->{
            checkpoint();aboveText=!aboveText;changed();message="";
        });
        y+=ROW_HEIGHT;
        if(!layers.isEmpty())control("Remove PNG",x,y,67,this::removeSelectedImage);
        control("Clear artwork",layers.isEmpty()?x:x+71,y,layers.isEmpty()?SIDEBAR_WIDTH:67,
                false,loaded&&(!canvas.empty()||!layers.isEmpty()),this::clearArtwork);
    }
    private void renderPlacementTools(GuiGraphics g,int y){
        int x=sidebarX;
        var font=Minecraft.getInstance().font;
        g.drawString(font,imported!=null?"Place PNG":"Edit PNG",x,y,TEXT,true);
        g.drawString(font,"Drag the image to move it.",x,y+12,MUTED_TEXT,true);
        g.drawString(font,"Pull a corner to resize.",x,y+23,MUTED_TEXT,true);
        y+=36;
        if(imported!=null){
            control("HQ Original",x,y,67,pendingHq,()->setImportQuality(true));
            control("LQ Pixelated",x+71,y,67,!pendingHq,()->setImportQuality(false));
            y+=ROW_HEIGHT;
        }
        control(imported!=null?"Place":"Done",x,y,67,true,canPlaceImport(),()->{
            if(imported!=null)place();
            else applyImagePlacement();
        });
        control("Back",x+71,y,67,this::discardPlacement);
    }
    private void renderControl(GuiGraphics g,Control control,int mouseX,int mouseY){
        int x=control.x,y=control.y,w=control.w;
        int background=!control.enabled?0xFF342A23:control.selected?0xFF825D38:
                control.contains(mouseX,mouseY)?0xFF624A36:0xFF423126;
        g.fill(x,y,x+w,y+CONTROL_HEIGHT,background);
        if(control.selected&&control.enabled)g.renderOutline(x,y,w,CONTROL_HEIGHT,ACCENT);
        g.drawCenteredString(Minecraft.getInstance().font,control.text,x+w/2,y+4,control.enabled?TEXT:0xFFAE9B86);
    }
    private void renderCanvas(GuiGraphics g,int mouseX,int mouseY){
        g.pose().pushPose();
        g.pose().translate(canvasX,canvasY,0);
        g.pose().scale(canvasScale,canvasScale,1);
        g.fill(0,0,PAPER_WIDTH,PAPER_HEIGHT,0xFFF4E9CF);
        if(loaded){
            if(previewDirty)updatePreview();
            List<PageAsset.Layer> visible=visibleLayers();
            pruneImagePreviews(visible);
            if(aboveText)renderTextPreview(g);
            g.pose().pushPose();if(aboveText)g.pose().translate(0,0,10);
            RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
            for(var layer:visible){
                var texture=imagePreviews.computeIfAbsent(layer.source(),source->ClientAssets.upload(
                        "draft_image/"+nextImagePreview++,source.width(),source.height(),source::pixel,true));
                ClientAssets.drawLayer(g,texture,layer,0,0,1);
            }
            g.blit(previewId,0,0,PAPER_WIDTH,PAPER_HEIGHT,0,0,PAPER_WIDTH,PAPER_HEIGHT,PAPER_WIDTH,PAPER_HEIGHT);
            RenderSystem.disableBlend();
            g.pose().popPose();
            if(!aboveText)renderTextPreview(g);
            g.renderOutline(-1,-1,PAPER_WIDTH+2,PAPER_HEIGHT+2,ACCENT);
            if(isPositioning())renderImageHandles(g,mouseX,mouseY);
            else if(showSelectedImage){
                var r=selectedLayer().rect();
                g.renderOutline(r.x(),r.y(),r.width(),r.height(),HANDLE_COLOR);
            }
            else if(!busy&&!saving&&!sizing&&onCanvas(mouseX,mouseY))renderBrushCursor(g,px(mouseX),py(mouseY));
        }
        g.pose().popPose();
    }
    private void renderBrushCursor(GuiGraphics g,int centerX,int centerY){
        int size=toolSize(),start=PixelCanvas.brushStart(size),end=PixelCanvas.brushEnd(size);
        g.pose().pushPose();
        g.pose().translate(0,0,30);
        if(size==1){
            int left=Math.max(0,centerX-1),top=Math.max(0,centerY-1);
            int right=Math.min(PAPER_WIDTH,centerX+2),bottom=Math.min(PAPER_HEIGHT,centerY+2);
            g.fill(left,top,right,bottom,0xFFFFFAEA);
        }
        for(int dy=start;dy<end;dy++)for(int dx=start;dx<end;dx++){
            int x=centerX+dx,y=centerY+dy;
            if(x<0||x>=PAPER_WIDTH||y<0||y>=PAPER_HEIGHT||!PixelCanvas.inBrush(dx,dy,size))continue;
            boolean edge=!PixelCanvas.inBrush(dx-1,dy,size)||!PixelCanvas.inBrush(dx+1,dy,size)
                    ||!PixelCanvas.inBrush(dx,dy-1,size)||!PixelCanvas.inBrush(dx,dy+1,size);
            int tint=eraser?0x70FFFFFF:0x70000000|(color&0xFFFFFF);
            int preview=edge?((dx+dy)%2==0?0xFF24211D:0xFFFFFAEA):tint;
            g.fill(x,y,x+1,y+1,preview);
        }
        g.flush();
        g.pose().popPose();
    }
    private void renderTextPreview(GuiGraphics g){
        var mc=Minecraft.getInstance();g.pose().pushPose();g.pose().translate(0,0,aboveText?0:20);
        for(int i=0;i<Math.min(128/mc.font.lineHeight,textLines.size());i++)g.drawString(mc.font,textLines.get(i),0,i*mc.font.lineHeight,0xFF55452D,false);
        g.flush();g.pose().popPose();
    }
    private void control(String text,int x,int y,int width,Runnable action){control(text,x,y,width,false,action);}
    private void control(String text,int x,int y,int width,boolean selected,Runnable action){
        control(text,x,y,width,selected,loaded||text.equals("Cancel"),action);
    }
    private void control(String text,int x,int y,int width,boolean selected,boolean enabled,Runnable action){
        controls.add(new Control(text,x,y,width,selected,enabled&&!busy&&!saving,action));
    }
    private int toolSize(){return eraser?eraserSize:brushSize;}
    private void setToolSize(int size){
        int bounded=Math.clamp(size,1,MAX_SIZE);
        if(eraser)eraserSize=bounded;
        else brushSize=bounded;
    }
    private int sliderStart(){return sidebarX+76;}
    private int sliderEnd(){return sidebarX+SIDEBAR_WIDTH-4;}
    private boolean overSizeSlider(double x,double y){
        return x>=sliderStart()-3&&x<=sliderEnd()+3&&y>=sliderY&&y<sliderY+CONTROL_HEIGHT;
    }
    private void adjustSize(double x){
        setToolSize(1+(int)Math.round((x-sliderStart())*(MAX_SIZE-1)/(sliderEnd()-sliderStart())));
    }
    void click(double mx,double my,int button){
        if(button!=0||busy||saving)return;
        for(Control c:controls)if(c.contains(mx,my)){
            if(c.enabled)c.action.run();return;
        }
        if(!loaded)return;
        if(isPositioning()){beginImageDrag(mx,my);return;}
        if(overSizeSlider(mx,my)){sizing=true;adjustSize(mx);return;}
        if(mx>=sidebarX&&mx<sidebarX+136&&my>=paletteY&&my<paletteY+24){
            int index=((int)my-paletteY)/12*8+((int)mx-sidebarX)/17;
            if(index>=0&&index<COLORS.length){color=COLORS[index];eraser=false;}return;
        }
        if(!onCanvas(mx,my))return;lastX=px(mx);lastY=py(my);
        checkpoint();stroke=true;canvas.line(lastX,lastY,lastX,lastY,toolSize(),eraser?0:color);changed();
    }
    void drag(double mx,double my){
        if(!loaded||busy||saving)return;
        if(sizing)adjustSize(mx);
        else if(imageDrag!=null)dragImage(mx,my);
        else if(stroke){
            int nx=Math.max(0,Math.min(113,px(mx))),ny=Math.max(0,Math.min(127,py(my)));
            canvas.line(lastX,lastY,nx,ny,toolSize(),eraser?0:color);lastX=nx;lastY=ny;changed();
        }
    }
    void release(){stroke=false;imageDrag=null;sizing=false;}
    void key(int key){
        if(busy||saving)return;
        if(key==GLFW.GLFW_KEY_ESCAPE){
            if(isPositioning())discardPlacement();
            else if(optionsOpen)optionsOpen=false;
            else cancel();
            return;
        }
        if(!loaded||isPositioning())return;
        if(Screen.hasControlDown()&&key==GLFW.GLFW_KEY_Z)restore(Screen.hasShiftDown()?history.redo(canvas.pixels(),layers,aboveText):history.undo(canvas.pixels(),layers,aboveText));
        if(Screen.hasControlDown()&&key==GLFW.GLFW_KEY_Y)restore(history.redo(canvas.pixels(),layers,aboveText));
    }
    private boolean onCanvas(double x,double y){return x>=canvasX&&x<canvasX+PAPER_WIDTH*canvasScale&&y>=canvasY&&y<canvasY+PAPER_HEIGHT*canvasScale;}
    private int px(double x){return (int)Math.floor((x-canvasX)/canvasScale);}
    private int py(double y){return (int)Math.floor((y-canvasY)/canvasScale);}
    private void checkpoint(){history.checkpoint(canvas.pixels(),layers,aboveText);}
    private void restore(PageHistory.State state){
        if(state==null)return;
        var selected=selectedImage<0?null:selectedLayer().source();
        canvas.replace(state.drawing());layers=state.layers();aboveText=state.aboveText();
        selectedImage=Math.clamp(selectedImage,0,Math.max(0,layers.size()-1));
        if(layers.isEmpty())selectedImage=-1;
        for(int i=0;i<layers.size();i++)if(layers.get(i).source()==selected){selectedImage=i;break;}
        changed();message="";
    }
    private void changed(){dirty=true;discardConfirmed=false;previewDirty=true;}
    private void importPng(){
        busy=true;
        CompletableFuture.supplyAsync(()->{
            var selected=FileDialogs.loadFile("","Import PNG artwork","PNG images",false,"*.png");if(selected.isEmpty())return null;
            try{return PngImport.read(Path.of(selected.get()));}catch(Exception e){throw new IllegalArgumentException("PNG rejected",e);}
        }).whenComplete((image,error)->Minecraft.getInstance().execute(()->{
            busy=false;if(context.panel!=this)return;
            if(error!=null){message="PNG rejected. Maximum 2048 x 2048, 8 MiB; PNG format only.";return;}
            if(image==null){message="Import cancelled";return;}beginImport(image);
        }));
    }
    void beginImport(BufferedImage image){
        release();optionsOpen=false;imported=image;
        pendingSource=new PageAsset.Source(image.getWidth(),image.getHeight(),image.getRGB(0,0,image.getWidth(),image.getHeight(),null,0,image.getWidth()));
        double fit=Math.min((double)PAPER_WIDTH/image.getWidth(),(double)PAPER_HEIGHT/image.getHeight());
        if(!layers.isEmpty())fit*=.5;
        int width=Math.max(1,(int)Math.round(image.getWidth()*fit));
        int height=Math.max(1,(int)Math.round(image.getHeight()*fit));
        setRect(initialPlacement(width,height));
        setImportQuality(true);
    }
    private void setImportQuality(boolean highQuality){
        pendingHq=highQuality;
        previewDirty=true;
        message=!highQuality?"Flattens the PNG into the drawing.":canPlaceImport()
                ?"Keeps the PNG's original detail.":"HQ limit reached on this page. Choose LQ or remove a PNG.";
    }
    private PageAsset.Rect initialPlacement(int width,int height){
        if(layers.isEmpty())return new PageAsset.Rect((PAPER_WIDTH-width)/2,(PAPER_HEIGHT-height)/2,width,height);
        // Start new images in the corner that covers the least existing artwork.
        int bestOverlap=Integer.MAX_VALUE;
        PageAsset.Rect best=null;
        for(int y:new int[]{0,PAPER_HEIGHT-height})for(int x:new int[]{0,PAPER_WIDTH-width}){
            int overlap=0;
            for(var layer:layers){
                var r=layer.rect();
                int w=Math.max(0,Math.min(x+width,r.x()+r.width())-Math.max(x,r.x()));
                int h=Math.max(0,Math.min(y+height,r.y()+r.height())-Math.max(y,r.y()));
                overlap+=w*h;
            }
            if(overlap<bestOverlap){bestOverlap=overlap;best=new PageAsset.Rect(x,y,width,height);}
        }
        return best;
    }
    private void moveImage(){
        release();optionsOpen=false;movingExisting=true;
        setRect(selectedLayer().rect());
        message="";
    }
    private boolean isPositioning(){return imported!=null||movingExisting;}
    private PageAsset.Rect rect(){return new PageAsset.Rect(layerX,layerY,layerW,layerH);}
    private void setRect(PageAsset.Rect rect){
        layerX=rect.x();layerY=rect.y();layerW=rect.width();layerH=rect.height();
    }
    private PageAsset.Layer selectedLayer(){return layers.get(selectedImage);}
    private List<PageAsset.Layer> visibleLayers(){
        if(!movingExisting&&(imported==null||!pendingHq))return layers;
        List<PageAsset.Layer> result=new ArrayList<>(layers);
        if(movingExisting)result.set(selectedImage,selectedLayer().at(rect()));
        else result.add(new PageAsset.Layer(pendingSource,rect()));
        return result;
    }
    private void renderImageHandles(GuiGraphics g,int mouseX,int mouseY){
        g.pose().pushPose();
        g.pose().translate(0,0,30);
        g.renderOutline(layerX,layerY,layerW,layerH,HANDLE_COLOR);
        for(int y=0;y<2;y++)for(int x=0;x<2;x++){
            int cx=layerX+x*layerW,cy=layerY+y*layerH;
            boolean hover=nearHandle(mouseX,mouseY,cx,cy);
            g.fill(cx-2,cy-2,cx+3,cy+3,0xFF1F252A);
            g.fill(cx-1,cy-1,cx+2,cy+2,hover?0xFFFFFFFF:HANDLE_COLOR);
        }
        g.flush();
        g.pose().popPose();
    }
    private boolean nearHandle(double mouseX,double mouseY,int x,int y){
        return Math.abs(mouseX-canvasX-x*canvasScale)<=HANDLE_HIT_RADIUS
                &&Math.abs(mouseY-canvasY-y*canvasScale)<=HANDLE_HIT_RADIUS;
    }
    private void beginImageDrag(double mx,double my){
        double x=(mx-canvasX)/canvasScale,y=(my-canvasY)/canvasScale;
        boolean inside=x>=layerX&&x<layerX+layerW&&y>=layerY&&y<layerY+layerH;
        int horizontal=x<layerX+layerW/2.0?-1:1,vertical=y<layerY+layerH/2.0?-1:1;
        int cornerX=horizontal<0?layerX:layerX+layerW,cornerY=vertical<0?layerY:layerY+layerH;
        boolean tiny=layerW*canvasScale<=2*HANDLE_HIT_RADIUS||layerH*canvasScale<=2*HANDLE_HIT_RADIUS;
        if(nearHandle(mx,my,cornerX,cornerY)&&!(tiny&&inside)){
            imageDrag=new ImageDrag(horizontal,vertical,mx,my,rect());
        }else if(inside){
            imageDrag=new ImageDrag(0,0,mx,my,rect());
        }
    }
    private void dragImage(double mx,double my){
        PageAsset.Rect initial=imageDrag.initial();
        double dx=(mx-imageDrag.mouseX())/canvasScale,dy=(my-imageDrag.mouseY())/canvasScale;
        PageAsset.Rect next;
        if(imageDrag.horizontal()==0){
            int x=Math.clamp(initial.x()+(int)Math.round(dx),0,PAPER_WIDTH-initial.width());
            int y=Math.clamp(initial.y()+(int)Math.round(dy),0,PAPER_HEIGHT-initial.height());
            next=new PageAsset.Rect(x,y,initial.width(),initial.height());
        }else{
            next=resizeImage(initial,dx,dy,imageDrag.horizontal(),imageDrag.vertical());
        }
        if(next.equals(rect()))return;
        setRect(next);
        if(imported!=null&&!pendingHq)previewDirty=true;
    }
    private PageAsset.Rect resizeImage(PageAsset.Rect initial,double dx,double dy,int horizontal,int vertical){
        if(dx==0&&dy==0)return initial;
        int anchorX=horizontal>0?initial.x():initial.x()+initial.width();
        int anchorY=vertical>0?initial.y():initial.y()+initial.height();
        int availableWidth=horizontal>0?PAPER_WIDTH-anchorX:anchorX;
        int availableHeight=vertical>0?PAPER_HEIGHT-anchorY:anchorY;
        int sourceWidth=imported!=null?imported.getWidth():selectedLayer().source().width();
        int sourceHeight=imported!=null?imported.getHeight():selectedLayer().source().height();
        int longest=Math.max(sourceWidth,sourceHeight);
        double widthRatio=(double)sourceWidth/longest,heightRatio=(double)sourceHeight/longest;
        // Project the pointer movement onto the diagonal to keep the image proportions.
        double desiredWidth=initial.width()+horizontal*dx,desiredHeight=initial.height()+vertical*dy;
        double length=(desiredWidth*widthRatio+desiredHeight*heightRatio)/(widthRatio*widthRatio+heightRatio*heightRatio);
        double limit=Math.min(availableWidth/widthRatio,availableHeight/heightRatio);
        length=Math.clamp(length,1,limit);
        int width=Math.clamp((int)Math.round(length*widthRatio),1,availableWidth);
        int height=Math.clamp((int)Math.round(length*heightRatio),1,availableHeight);
        return new PageAsset.Rect(horizontal>0?anchorX:anchorX-width,vertical>0?anchorY:anchorY-height,width,height);
    }
    private void discardPlacement(){
        release();
        imported=null;pendingSource=null;movingExisting=false;previewDirty=true;message="";
    }
    private void applyImagePlacement(){
        PageAsset.Rect placement=rect();
        if(!placement.equals(selectedLayer().rect())){
            checkpoint();
            var updated=new ArrayList<>(layers);
            updated.set(selectedImage,selectedLayer().at(placement));
            layers=List.copyOf(updated);
            changed();
        }
        discardPlacement();
    }
    private int[] composedDrawing(){
        int[] pixels=canvas.pixels();if(imported==null||pendingHq)return pixels;
        BufferedImage scaled=new BufferedImage(layerW,layerH,BufferedImage.TYPE_INT_ARGB);var graphics=scaled.createGraphics();
        graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(imported,0,0,layerW,layerH,null);graphics.dispose();
        for(int y=0;y<layerH;y++)for(int x=0;x<layerW;x++){
            int index=(layerY+y)*114+layerX+x;pixels[index]=PixelCanvas.blend(pixels[index],scaled.getRGB(x,y));
        }return pixels;
    }
    private boolean canPlaceImport(){
        return imported==null||!pendingHq||
                (layers.size()<PageAsset.MAX_LAYERS&&PageAsset.imageBytes(layers)+pendingSource.bytes()<=PageAsset.MAX_IMAGE_BYTES);
    }
    private void place(){
        if(imported==null||!canPlaceImport())return;checkpoint();
        if(pendingHq){
            var updated=new ArrayList<>(layers);
            updated.add(new PageAsset.Layer(pendingSource,rect()));
            layers=List.copyOf(updated);
            selectedImage=layers.size()-1;
        }else canvas.replace(composedDrawing());
        discardPlacement();
        changed();message="PNG placed. Save to share.";
    }
    private void save(){
        if(!ready||!loaded)return;
        saving=true;message="Preparing artwork...";
        if(Artwork.read(context.book()).pages().containsKey(page)&&java.util.Arrays.equals(originalDrawing,canvas.pixels())&&originalLayers.equals(layers)){
            ClientIntegration.saveOrder(context,aboveText);return;
        }
        PageAsset asset=new PageAsset(canvas.pixels(),layers);boolean empty=canvas.empty()&&layers.isEmpty();
        boolean savedAbove=aboveText;
        CompletableFuture.supplyAsync(()->empty?new byte[0]:PageCodec.encode(asset)).whenComplete((bytes,error)->Minecraft.getInstance().execute(()->{
            if(context.panel!=this)return;if(error!=null){error("Artwork could not be prepared within the size limit");return;}ClientIntegration.save(context,bytes,savedAbove);
        }));
    }
    private void cancel(){
        if((dirty||imported!=null)&&!discardConfirmed){discardConfirmed=true;message="Unsaved changes. Click Cancel again to discard.";return;}
        dispose();context.panel=null;
    }
    private void clearArtwork(){
        checkpoint();
        canvas.replace(new int[RasterCodec.PIXELS]);
        layers=List.of();selectedImage=-1;
        changed();message="Artwork cleared. Undo to restore.";
    }
    private void removeSelectedImage(){
        checkpoint();
        var updated=new ArrayList<>(layers);
        updated.remove(selectedImage);
        layers=List.copyOf(updated);
        selectedImage=Math.min(selectedImage,layers.size()-1);
        changed();message="PNG removed. Undo to restore.";
    }
    private void updatePreview(){
        if(previewId!=null)Minecraft.getInstance().getTextureManager().release(previewId);
        int[] pixels=composedDrawing();previewId=ClientAssets.upload("draft_drawing",114,128,i->pixels[i],false);previewDirty=false;
    }
    private void pruneImagePreviews(List<PageAsset.Layer> visible){
        imagePreviews.entrySet().removeIf(entry->{
            for(var layer:visible)if(layer.source()==entry.getKey())return false;
            Minecraft.getInstance().getTextureManager().release(entry.getValue());
            return true;
        });
    }
    void dispose(){
        if(previewId!=null)Minecraft.getInstance().getTextureManager().release(previewId);previewId=null;
        pruneImagePreviews(List.of());imported=null;pendingSource=null;layers=List.of();selectedImage=-1;
    }
}
