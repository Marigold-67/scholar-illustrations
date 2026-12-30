package dev.marigold.illustrations.client;

import dev.marigold.illustrations.*;
import dev.marigold.illustrations.integration.EditAccess;
import dev.marigold.illustrations.integration.SpreadAccess;
import io.github.mortuusars.scholar.client.gui.screen.edit.InHandSpreadBookEditScreen;
import io.github.mortuusars.scholar.client.gui.screen.view.InHandSpreadBookViewScreen;
import io.github.mortuusars.scholar.client.gui.screen.view.BookViewAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Opt-in development harness. Excluded from all normal release builds. */
@EventBusSubscriber(modid=Illustrations.ID,value=Dist.CLIENT)
public final class ClientSmoke {
    private static int state,ticks,total;
    private static String world,firstHash,secondHash,initialHqHash;
    private static BlockPos chest;
    private static CompletableFuture<Void> task;
    private static final StringBuilder result=new StringBuilder();
    private static boolean complete;
    private static boolean renderedBrushPreview;
    private static long drawingOpenedAt;
    private static int paperPixel;
    private static PageAsset.Rect resizedRect,placementBeforeEdit;
    private static int[] drawingBeforePngTest;
    private static BufferedImage tinyPng;
    private static PageAsset.Rect secondPngRect;
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void pass(String message)throws Exception{
        result.append("PASS: ").append(message).append('\n');
        Illustrations.LOG.info("SMOKE PASS: {}",message);write();
    }
    private static void write()throws Exception{
        String filename=System.getProperty("scholar_illustrations.smokeExisting")!=null?"smoke-existing-book.txt":
                Boolean.getBoolean("scholar_illustrations.smokeReload")?"smoke-client-restart.txt":"smoke-results.txt";
        Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve(filename),result);
    }
    private static Object field(Object object,String name)throws Exception{Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
    @SuppressWarnings("unchecked")
    private static List<PageAsset.Layer> layers(IllustrationPanel panel)throws Exception{
        return (List<PageAsset.Layer>)field(panel,"layers");
    }
    private static PageAsset.Layer firstLayer(IllustrationPanel panel)throws Exception{
        return layers(panel).getFirst();
    }
    private static boolean showsPendingPng(IllustrationPanel panel)throws Exception{
        return ((Map<?,?>)field(panel,"imagePreviews")).containsKey(field(panel,"pendingSource"));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void renderBrushPreview(ScreenEvent.Render.Pre event)throws Exception{
        if(state!=42||complete||!ClientIntegration.isIllustrating(event.getScreen()))return;
        var panel=context().panel;
        int x=(int)field(panel,"canvasX"),y=(int)field(panel,"canvasY");
        float scale=(float)field(panel,"canvasScale");
        event.setCanceled(true);
        panel.render(event.getGuiGraphics(),Math.round(x+58*scale),Math.round(y+60*scale));
        renderedBrushPreview=true;
    }
    private static ClientIntegration.Context context()throws Exception{
        Field f=ClientIntegration.class.getDeclaredField("current");f.setAccessible(true);return (ClientIntegration.Context)f.get(null);
    }
    private static void next(){state++;ticks=0;}
    private static Button button(String label){
        return Minecraft.getInstance().screen.children().stream().filter(c->c instanceof Button b&&b.getMessage().getString().equals(label))
                .map(c->(Button)c).findFirst().orElseThrow();
    }
    private static void press(String label){
        Button b=button(label);check(b.visible&&b.active,"Button unavailable: "+label);b.onPress();
    }
    private static void control(IllustrationPanel panel,String... labels)throws Exception{
        for(Object control:(List<?>)field(panel,"controls")){
            if(List.of(labels).contains(field(control,"text"))){
                panel.click((int)field(control,"x")+3,(int)field(control,"y")+3,0);
                return;
            }
        }
        throw new AssertionError("Missing illustration control: "+List.of(labels));
    }
    private static PageAsset.Rect previewRect(IllustrationPanel panel)throws Exception{
        return new PageAsset.Rect((int)field(panel,"layerX"),(int)field(panel,"layerY"),
                (int)field(panel,"layerW"),(int)field(panel,"layerH"));
    }
    private static void dragImage(IllustrationPanel panel,int x,int y,int dx,int dy)throws Exception{
        double scale=(float)field(panel,"canvasScale");
        double mx=(int)field(panel,"canvasX")+x*scale,my=(int)field(panel,"canvasY")+y*scale;
        panel.click(mx,my,0);
        panel.drag(mx+dx*scale,my+dy*scale);
        panel.release();
    }
    private static int screenshotPixel(Minecraft mc,double x,double y,String filename)throws Exception{
        double scale=mc.getWindow().getGuiScale();
        try(var screenshot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            screenshot.writeToFile(mc.gameDirectory.toPath().resolve(filename));
            return screenshot.getPixelRGBA((int)(x*scale),(int)(y*scale))&0xFFFFFF;
        }
    }
    private static void assertPageStrokeVisible(String filename)throws Exception{
        Minecraft mc=Minecraft.getInstance();SpreadAccess spread=(SpreadAccess)mc.screen;
        double scale=mc.getWindow().getGuiScale();
        int x=(int)((spread.illustrations$left()+22+90)*scale+scale/2);
        int y=(int)((spread.illustrations$top()+21+90)*scale+scale/2);
        try(var screenshot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            screenshot.writeToFile(mc.gameDirectory.toPath().resolve(filename));
            int pixel=screenshot.getPixelRGBA(x,y);
            check((pixel&0xFFFFFF)==0x222222,"Saved stroke is missing from the visible writable book page; pixel="+Integer.toHexString(pixel));
        }
    }
    private static void assertImportedImageVisible()throws Exception{
        Minecraft mc=Minecraft.getInstance();SpreadAccess spread=(SpreadAccess)mc.screen;double scale=mc.getWindow().getGuiScale();
        int x=(int)((spread.illustrations$left()+22+60)*scale+scale/2);
        int y=(int)((spread.illustrations$top()+21+70)*scale+scale/2);
        try(var screenshot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            int pixel=screenshot.getPixelRGBA(x,y),r=pixel&255,g=(pixel>>>8)&255,b=(pixel>>>16)&255;
            check(b>r+20&&b>g+10,"Saved PNG is missing from the visible book page; pixel="+Integer.toHexString(pixel));
        }
    }
    private static void assertTextOrder(boolean above,String filename)throws Exception{
        Minecraft mc=Minecraft.getInstance();SpreadAccess spread=(SpreadAccess)mc.screen;double scale=mc.getWindow().getGuiScale();int covered=0,visible=0;
        try(var screenshot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            for(int py=0;py<9;py++)for(int px=0;px<100;px++){
                int x=(int)((spread.illustrations$left()+22+px)*scale+scale/2),y=(int)((spread.illustrations$top()+21+py)*scale+scale/2);
                if((screenshot.getPixelRGBA(x,y)&0xFFFFFF)==0x3333AA)covered++;else visible++;
            }
            screenshot.writeToFile(mc.gameDirectory.toPath().resolve(filename));
        }
        check(covered>500,"Opaque scribble missing from page");
        check(above?visible==0:visible>5,"Wrong text order: above="+above+", visible="+visible+", covered="+covered);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("scholar_illustrations.smokeTest")||Boolean.getBoolean("scholar_illustrations.smokeStress")||complete)return;
        Minecraft mc=Minecraft.getInstance();ticks++;total++;
        try{
            if(total>18000)throw new AssertionError("Smoke run timed out in phase "+state);
            if(ticks<15)return;
            switch(state){
                case 0->{
                    if(mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen){
                        mc.options.onboardAccessibility=false;mc.options.save();mc.setScreen(new TitleScreen());return;
                    }
                    if(!(mc.screen instanceof TitleScreen))return;
                    if(System.getProperty("scholar_illustrations.smokeExisting")!=null){
                        world=System.getProperty("scholar_illustrations.smokeExisting");state=22;ticks=0;
                        mc.createWorldOpenFlows().openWorld(world,()->mc.setScreen(new TitleScreen()));return;
                    }
                    if(Boolean.getBoolean("scholar_illustrations.smokeReload")){
                        var props=new java.util.Properties();
                        try(var stream=Files.newInputStream(mc.gameDirectory.toPath().resolve("smoke-reload.properties"))){props.load(stream);}
                        world=props.getProperty("world");secondHash=props.getProperty("hash");state=14;ticks=0;
                        mc.createWorldOpenFlows().openWorld(world,()->mc.setScreen(new TitleScreen()));return;
                    }
                    world="scholar-illustrations-test-"+System.currentTimeMillis();
                    mc.options.renderDistance().set(2);mc.options.simulationDistance().set(5);
                    mc.options.pauseOnLostFocus=false;
                    LevelSettings settings=new LevelSettings("Scholar Illustrations Test",GameType.CREATIVE,false,Difficulty.PEACEFUL,
                            true,new GameRules(),WorldDataConfiguration.DEFAULT);
                    next();
                    mc.createWorldOpenFlows().createFreshLevel(world,settings,new WorldOptions(42,false,false),
                            registry->registry.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),new TitleScreen());
                }
                case 1->{
                    if(mc.player==null||mc.getSingleplayerServer()==null)return;
                    var server=mc.getSingleplayerServer();var uuid=mc.player.getUUID();
                    task=server.submit(()->{
                        var player=server.getPlayerList().getPlayer(uuid);
                        ItemStack book=new ItemStack(Items.WRITABLE_BOOK);
                        book.set(DataComponents.WRITABLE_BOOK_CONTENT,new WritableBookContent(List.of(Filterable.passThrough("\u00a7lJournal\u00a7r\nPreserved Scholar text"))));
                        player.getInventory().setItem(0,book);player.getInventory().selected=0;player.inventoryMenu.broadcastChanges();
                    });next();
                }
                case 2->{
                    if(!task.isDone()||mc.player==null||!mc.player.getMainHandItem().is(Items.WRITABLE_BOOK))return;
                    mc.setScreen(new InHandSpreadBookEditScreen(mc.player.getMainHandItem(),InteractionHand.MAIN_HAND));
                    pass("Scholar editor opens with original formatted text");
                    state=20;ticks=0;
                }
                case 3->{
                    var ctx=context();if(ctx==null||ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    Screenshot.grab(mc.gameDirectory,"scholar-illustration-panel-test.png",mc.getMainRenderTarget(),component->{});
                    var panel=ctx.panel;int x=(int)field(panel,"canvasX"),y=(int)field(panel,"canvasY");float z=(float)field(panel,"canvasScale");
                    NeoForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(mc.screen,x+8.5*z,y+8.5*z,0));
                    NeoForge.EVENT_BUS.post(new ScreenEvent.MouseDragged.Pre(mc.screen,x+90.5*z,y+90.5*z,0,82*z,82*z));
                    NeoForge.EVENT_BUS.post(new ScreenEvent.MouseButtonReleased.Pre(mc.screen,x+90.5*z,y+90.5*z,0));
                    PixelCanvas canvas=(PixelCanvas)field(panel,"canvas");check(!canvas.empty(),"Drawing input did not reach canvas");
                    state=50;ticks=0;
                }
                case 50->{
                    var panel=context().panel;
                    control(panel,"Undo");check(((PixelCanvas)field(panel,"canvas")).empty(),"Undo failed");
                    state=51;ticks=0;
                }
                case 51->{
                    var panel=context().panel;
                    PixelCanvas canvas=(PixelCanvas)field(panel,"canvas");
                    control(panel,"Redo");check(!canvas.empty(),"Redo failed");
                    int x=(int)field(panel,"canvasX"),y=(int)field(panel,"canvasY");float z=(float)field(panel,"canvasScale");
                    control(panel,"Eraser");panel.click(x+8.5*z,y+8.5*z,0);panel.release();
                    check(canvas.pixels()[8*114+8]==0,"Eraser tool failed");
                    state=52;ticks=0;
                }
                case 52->{
                    var panel=context().panel;
                    control(panel,"Undo");control(panel,"Brush");
                    pass("Brush input routed through NeoForge screen events; undo and redo work inside Scholar");
                    control(panel,"Save");state=4;ticks=0;
                }
                case 4->{
                    var ctx=context();if(ctx.panel!=null)return;
                    assertPageStrokeVisible("regression-after-save.png");
                    pass("Saved drawing is visibly rendered on the writable book page before signing");
                    Artwork art=Artwork.read(ctx.book());check(art.pages().size()==1,"Illustration was not saved");firstHash=art.pages().get(0);
                    pass("Drawing upload acknowledged by server; book stores content hash");press("Draw L");next();
                }
                case 5->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    var panel=ctx.panel;PixelCanvas canvas=(PixelCanvas)field(panel,"canvas");check(!canvas.empty(),"Saved drawing did not reopen");
                    BufferedImage fixture=new BufferedImage(1024,512,BufferedImage.TYPE_INT_ARGB);
                    var random=new java.util.Random(72);
                    for(int y=0;y<512;y++)for(int x=0;x<1024;x++)fixture.setRGB(x,y,random.nextInt());
                    for(int y=80;y<460;y++)for(int x=80;x<960;x++)fixture.setRGB(x,y,0xAA4488DD);
                    fixture.setRGB(0,0,0x7F123456);
                    Path file=mc.gameDirectory.toPath().resolve("fixture.png");ImageIO.write(fixture,"png",file.toFile());
                    BufferedImage decoded=PngImport.read(file);Files.delete(file);panel.beginImport(decoded);
                    state=53;ticks=0;
                }
                case 53->{
                    var panel=context().panel;
                    var initial=previewRect(panel);
                    dragImage(panel,initial.x()+initial.width(),initial.y()+initial.height(),-12,-6);
                    var resized=previewRect(panel);
                    check(resized.x()==initial.x()&&resized.y()==initial.y()
                            &&resized.width()<initial.width()&&resized.width()==2*resized.height(),
                            "Corner resize did not preserve the opposite corner and image proportions");
                    dragImage(panel,resized.x()+resized.width()/2,resized.y()+resized.height()/2,5,5);
                    check(previewRect(panel).x()==resized.x()+5&&previewRect(panel).y()==resized.y()+5,"Image drag did not move the preview");
                    screenshotPixel(mc,2,2,"png-placement-handles.png");
                    control(panel,"Place");
                    check(field(panel,"imported")==null,"Place did not commit the import");
                    var image=firstLayer(panel);
                    check(image.source().width()==1024&&image.source().height()==512&&image.source().pixel(0)==0x7F123456,"HQ import resampled original pixels");
                    var canvas=(PixelCanvas)field(panel,"canvas");
                    check(PageCodec.encode(new PageAsset(canvas.pixels(),List.of(image))).length>30000,"Fixture did not exercise large transfers");
                    pass("Imported PNG moves and resizes with a fixed opposite corner, preserved proportions, and original source pixels");
                    state=54;ticks=0;
                }
                case 54->{
                    control(context().panel,"Save");state=6;ticks=0;
                }
                case 6->{
                    var ctx=context();if(ctx.panel!=null)return;secondHash=Artwork.read(ctx.book()).pages().get(0);
                    if(ClientAssets.get(secondHash)==null){ticks=0;return;}
                    assertPageStrokeVisible("regression-after-import.png");
                    assertImportedImageVisible();
                    pass("Imported transparent PNG is visibly rendered beside drawing on the writable book page");
                    check(!firstHash.equals(secondHash),"PNG did not alter stored artwork");
                    initialHqHash=secondHash;
                    check(ctx.book().get(DataComponents.WRITABLE_BOOK_CONTENT).pages().getFirst().raw().contains("\u00a7lJournal"),"Text formatting was lost");
                    pass("PNG plus drawing saved without original file; Scholar formatting retained");
                    press("Draw L");state=24;ticks=0;
                }
                case 7->{
                    if(!mc.player.getMainHandItem().is(Items.WRITTEN_BOOK))return;
                    check(secondHash.equals(Artwork.read(mc.player.getMainHandItem()).pages().get(0)),"Signing lost artwork");
                    mc.setScreen(new InHandSpreadBookViewScreen(BookViewAccess.fromItem(mc.player.getMainHandItem()),0xFFFFFF,InteractionHand.MAIN_HAND));
                    pass("Scholar signs illustrated book; normal Scholar reading screen opens");next();
                }
                case 8->{
                    assertTextOrder(true,"order-above-reader.png");pass("Signed Scholar reader renders artwork over its text");
                    Screenshot.grab(mc.gameDirectory,"scholar-reading-test.png",mc.getMainRenderTarget(),component->{});
                    var server=mc.getSingleplayerServer();var uuid=mc.player.getUUID();chest=mc.player.blockPosition().offset(1,0,0);
                    task=server.submit(()->{
                        var player=server.getPlayerList().getPlayer(uuid);var level=server.overworld();
                        level.setBlockAndUpdate(chest,Blocks.CHEST.defaultBlockState());
                        ((ChestBlockEntity)level.getBlockEntity(chest)).setItem(0,player.getMainHandItem().copy());
                        player.getInventory().setItem(0,ItemStack.EMPTY);player.inventoryMenu.broadcastChanges();server.saveEverything(true,true,true);
                    });next();
                }
                case 9->{
                    if(!task.isDone())return;task.join();pass("Signed book transferred into a real chest and world saved");
                    next();mc.level.disconnect();mc.disconnect(new TitleScreen());
                }
                case 10->{
                    if(mc.level!=null||mc.getSingleplayerServer()!=null)return;
                    ClientAssets.clear();pass("Integrated server shut down; client texture cache cleared");
                    mc.createWorldOpenFlows().openWorld(world,()->mc.setScreen(new TitleScreen()));next();
                }
                case 11->{
                    if(mc.player==null||mc.getSingleplayerServer()==null)return;
                    var server=mc.getSingleplayerServer();var uuid=mc.player.getUUID();
                    task=server.submit(()->{
                        var level=server.overworld();level.getChunkAt(chest);
                        ItemStack recovered=((ChestBlockEntity)level.getBlockEntity(chest)).getItem(0).copy();
                        check(secondHash.equals(Artwork.read(recovered).pages().get(0)),"World reload lost manifest");
                        Artwork.read(recovered).with(1,initialHqHash).write(recovered);
                        var player=server.getPlayerList().getPlayer(uuid);player.getInventory().setItem(0,recovered);player.inventoryMenu.broadcastChanges();
                    });next();
                }
                case 12->{
                    if(!task.isDone())return;task.join();
                    if(!initialHqHash.equals(Artwork.read(mc.player.getMainHandItem()).pages().get(1)))return;
                    // Clear both local assets to exercise a cold load of the visible spread.
                    Files.deleteIfExists(mc.gameDirectory.toPath().resolve("cache/scholar_illustrations/"+secondHash+".sia"));
                    Files.deleteIfExists(mc.gameDirectory.toPath().resolve("cache/scholar_illustrations/"+initialHqHash+".sia"));
                    ClientAssets.clear();
                    mc.setScreen(new InHandSpreadBookViewScreen(BookViewAccess.fromItem(mc.player.getMainHandItem()),0xFFFFFF,InteractionHand.MAIN_HAND));next();
                }
                case 13->{
                    if(ClientAssets.get(secondHash)==null||ClientAssets.get(initialHqHash)==null)return;
                    check(Artwork.read(mc.player.getMainHandItem()).isAboveText(0),"Restart lost text order");
                    assertTextOrder(true,"order-after-world-restart.png");
                    pass("Written book recovered after server restart; both visible pages load from a cold cache");
                    var props=new java.util.Properties();props.setProperty("world",world);props.setProperty("hash",secondHash);
                    try(var stream=Files.newOutputStream(mc.gameDirectory.toPath().resolve("smoke-reload.properties"))){props.store(stream,"Isolated development test fixture");}
                    result.append("NOT TESTED: native file picker interaction; two independent clients; dedicated WinterNode; 170-mod pack.\n");write();
                    complete=true;mc.level.disconnect();mc.disconnect(new TitleScreen());mc.stop();
                }
                case 14->{
                    if(mc.player==null||!mc.player.getMainHandItem().is(Items.WRITTEN_BOOK))return;
                    check(secondHash.equals(Artwork.read(mc.player.getMainHandItem()).pages().get(0)),"Client restart lost book reference");
                    mc.setScreen(new InHandSpreadBookViewScreen(BookViewAccess.fromItem(mc.player.getMainHandItem()),0xFFFFFF,InteractionHand.MAIN_HAND));next();
                }
                case 15->{
                    if(ClientAssets.get(secondHash)==null){ticks=0;return;}
                    check(Artwork.read(mc.player.getMainHandItem()).isAboveText(0),"Client restart lost text order");
                    assertTextOrder(true,"order-after-client-restart.png");
                    pass("Separate Minecraft client process reopens the saved world, book, and persistent image cache");
                    Files.writeString(mc.gameDirectory.toPath().resolve("smoke-client-restart.txt"),result);
                    complete=true;mc.level.disconnect();mc.disconnect(new TitleScreen());mc.stop();
                }
                case 20->{
                    check(!button("Draw L").visible&&!button("Draw R").visible,"Illustration tools should start hidden");
                    Screenshot.grab(mc.gameDirectory,"illustration-tools-collapsed.png",mc.getMainRenderTarget(),component->{});
                    var original=mc.screen;
                    press("Illustration tools");check(button("Draw L").visible&&button("Draw R").visible,"Toggle did not show the page controls");
                    press("Illustration tools");check(!button("Draw L").visible&&!button("Draw R").visible,"Toggle did not hide the page controls");
                    check(mc.screen==original,"Toggle replaced the Scholar editor");
                    press("Illustration tools");state=21;ticks=0;
                    pass("Small pencil toggle shows/hides compact page controls without rebuilding Scholar's screen");
                }
                case 21->{
                    Screenshot.grab(mc.gameDirectory,"illustration-tools-expanded.png",mc.getMainRenderTarget(),component->{});
                    drawingOpenedAt=mc.level.getGameTime();
                    press("Draw L");state=40;ticks=0;
                }
                case 40->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    check(!mc.screen.isPauseScreen()&&mc.level.getGameTime()>drawingOpenedAt,"Drawing paused the world");
                    var panel=ctx.panel;
                    int x=(int)field(panel,"canvasX"),y=(int)field(panel,"canvasY");float scale=(float)field(panel,"canvasScale");
                    check(scale>1&&x+114*scale<mc.screen.width&&y+128*scale<mc.screen.height,
                            "Page did not automatically grow to fit the full-screen layout");
                    int toolsLeft=(int)field(panel,"sidebarX");
                    check(x-toolsLeft==154&&Math.abs(2*x+114*scale-mc.screen.width)<=1 && Math.abs(2*y+128*scale-mc.screen.height)<=1,
                            "The page should be centered with the tools alongside");
                    paperPixel=screenshotPixel(mc,x+58*scale,y+60*scale,"live-drawing-view.png");
                    check(paperPixel==0xCFE9F4,"Expected parchment within the full-screen layout");
                    NeoForge.EVENT_BUS.post(new ScreenEvent.KeyPressed.Pre(mc.screen,GLFW.GLFW_KEY_TAB,0,0));
                    state=41;ticks=0;
                }
                case 41->{
                    var panel=context().panel;
                    int x=(int)field(panel,"canvasX"),y=(int)field(panel,"canvasY");float scale=(float)field(panel,"canvasScale");
                    check(screenshotPixel(mc,x+58*scale,y+60*scale,"live-drawing-after-tab.png")==paperPixel,
                            "Tab changed the visible drawing page");
                    pass("Full-screen drawing fits the page automatically and the world keeps running while the editor is open");
                    int sliderX=(int)field(panel,"sidebarX")+76,sliderY=(int)field(panel,"sliderY")+8;
                    panel.click(sliderX,sliderY,0);check((int)field(panel,"brushSize")==1,"Slider did not select the smallest brush");
                    panel.drag(sliderX+100,sliderY);panel.release();
                    check((int)field(panel,"brushSize")==16,"Dragging the slider did not reach the largest brush");
                    control(panel,"Eraser");panel.click(sliderX+15,sliderY,0);panel.release();control(panel,"Brush");
                    check((int)field(panel,"eraserSize")==5&&(int)field(panel,"brushSize")==16,"Tool sizes were not independent");
                    state=42;ticks=0;
                }
                case 42->{
                    if(!renderedBrushPreview)return;
                    var panel=context().panel;
                    int x=(int)field(panel,"canvasX"),y=(int)field(panel,"canvasY");float scale=(float)field(panel,"canvasScale");
                    check(screenshotPixel(mc,x+58*scale,y+60*scale,"live-drawing-brush-preview.png")!=paperPixel,
                            "Brush cursor missing from the automatically sized canvas");
                    check(((PixelCanvas)field(panel,"canvas")).empty(),"Brush preview altered the drawing");
                    panel.click((int)field(panel,"sidebarX")+76,(int)field(panel,"sliderY")+8,0);panel.release();
                    pass("Slider drag, separate eraser size and non-destructive brush preview work in-game");
                    state=3;ticks=0;
                }
                case 22->{
                    if(mc.player==null||!mc.player.getMainHandItem().is(Items.WRITABLE_BOOK))return;
                    check(!Artwork.read(mc.player.getMainHandItem()).pages().isEmpty(),"Old test book has no saved artwork");
                    mc.setScreen(new InHandSpreadBookEditScreen(mc.player.getMainHandItem(),InteractionHand.MAIN_HAND));
                    state=23;ticks=0;
                }
                case 23->{
                    if(context()==null||ClientAssets.get(Artwork.read(context().book()).pages().get(0))==null)return;
                    assertPageStrokeVisible("existing-artwork-recovered.png");
                    pass("Artwork saved by the old build is visible in the writable editor without reimporting or resaving it");
                    complete=true;mc.level.disconnect();mc.disconnect(new TitleScreen());mc.stop();
                }
                case 24->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    var panel=ctx.panel;var image=firstLayer(panel);
                    check(image!=null&&image.source().width()==1024&&image.source().pixel(0)==0x7F123456,"Saved HQ source did not reopen losslessly");
                    placementBeforeEdit=image.rect();
                    control(panel,"Edit PNG");state=55;ticks=0;
                }
                case 55->{
                    var panel=context().panel;
                    dragImage(panel,placementBeforeEdit.x(),placementBeforeEdit.y(),-100,-100);
                    var expanded=previewRect(panel);
                    check(expanded.x()==0&&expanded.x()+expanded.width()==placementBeforeEdit.x()+placementBeforeEdit.width()
                            &&expanded.y()+expanded.height()==placementBeforeEdit.y()+placementBeforeEdit.height(),
                            "Dragging past the page edge should clamp while anchoring the opposite corner");
                    control(panel,"Back");
                    check((firstLayer(panel)).rect().equals(placementBeforeEdit),"Back committed an image edit");
                    state=56;ticks=0;
                }
                case 56->{
                    control(context().panel,"Edit PNG");state=57;ticks=0;
                }
                case 57->{
                    var panel=context().panel;
                    var image=firstLayer(panel);
                    var initial=previewRect(panel);
                    dragImage(panel,initial.x(),initial.y(),12,6);
                    var smaller=previewRect(panel);
                    dragImage(panel,smaller.x()+smaller.width()/2,smaller.y()+smaller.height()/2,3,3);
                    control(panel,"Done");
                    var moved=firstLayer(panel);resizedRect=moved.rect();
                    check(moved.source()==image.source()&&resizedRect.width()<initial.width(),"Edit PNG did not preserve the source while resizing");
                    state=58;ticks=0;
                }
                case 58->{
                    var panel=context().panel;
                    control(panel,"Undo");
                    check((firstLayer(panel)).rect().equals(placementBeforeEdit),"Undo did not restore original placement");
                    state=59;ticks=0;
                }
                case 59->{
                    var panel=context().panel;
                    control(panel,"Redo");
                    check((firstLayer(panel)).rect().equals(resizedRect),"Layer undo/redo lost placement");
                    pass("Saved PNG resize and move are undoable together. Back discards a preview and handles respect page edges");
                    control(panel,"Save");state=25;ticks=0;
                }
                case 25->{
                    var ctx=context();if(ctx.panel!=null)return;
                    secondHash=Artwork.read(ctx.book()).pages().get(0);
                    if(ClientAssets.get(secondHash)==null){ticks=0;return;}
                    assertPageStrokeVisible("hq-resized-after-save.png");
                    press("Draw L");state=26;ticks=0;
                }
                case 26->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    var image=firstLayer(ctx.panel);
                    check(image.source().width()==1024&&image.source().height()==512&&image.source().pixel(0)==0x7F123456&&image.rect().equals(resizedRect),"Resize/save/reopen lost resolution or placement");
                    pass("Second HQ save/reopen retains 1024 x 512 source, exact full-color alpha pixel, new size and position");
                    var panel=ctx.panel;var canvas=(PixelCanvas)field(panel,"canvas");drawingBeforePngTest=canvas.pixels();
                    control(panel,"Options");state=61;ticks=0;
                }
                case 61->{
                    var panel=context().panel;
                    control(panel,"Remove PNG");
                    check(layers(panel).isEmpty()&&java.util.Arrays.equals(drawingBeforePngTest,((PixelCanvas)field(panel,"canvas")).pixels()),
                            "Remove PNG affected drawing");
                    state=62;ticks=0;
                }
                case 62->{
                    var panel=context().panel;
                    control(panel,"Undo");check((firstLayer(panel)).rect().equals(resizedRect),"Undo did not restore removed PNG");
                    tinyPng=new BufferedImage(2,2,BufferedImage.TYPE_INT_ARGB);tinyPng.setRGB(0,0,0xFFFF0000);
                    panel.beginImport(tinyPng);state=63;ticks=0;
                }
                case 63->{
                    var panel=context().panel;
                    check((boolean)field(panel,"pendingHq"),"A fresh import should default to HQ");
                    control(panel,"LQ Pixelated");state=75;ticks=0;
                }
                case 75->{
                    var panel=context().panel;
                    check(!(boolean)field(panel,"pendingHq")&&!showsPendingPng(panel),
                            "LQ did not update the import preview");
                    check(java.util.Arrays.equals(drawingBeforePngTest,((PixelCanvas)field(panel,"canvas")).pixels()),
                            "Switching preview quality changed the drawing before placement");
                    screenshotPixel(mc,2,2,"png-pixelated-preview.png");
                    control(panel,"HQ Original");state=76;ticks=0;
                }
                case 76->{
                    var panel=context().panel;
                    check((boolean)field(panel,"pendingHq")&&showsPendingPng(panel),
                            "Switching back to HQ did not restore the original PNG preview");
                    screenshotPixel(mc,2,2,"png-original-preview.png");
                    control(panel,"LQ Pixelated");
                    control(panel,"Place");
                    check(!java.util.Arrays.equals(drawingBeforePngTest,((PixelCanvas)field(panel,"canvas")).pixels())
                            &&(firstLayer(panel)).rect().equals(resizedRect),"Flattened import replaced the HQ PNG");
                    state=64;ticks=0;
                }
                case 64->{
                    var panel=context().panel;
                    control(panel,"Undo");
                    check(java.util.Arrays.equals(drawingBeforePngTest,((PixelCanvas)field(panel,"canvas")).pixels()),"Undo did not restore drawing after flattened import");
                    panel.beginImport(tinyPng);state=65;ticks=0;
                }
                case 65->{
                    var panel=context().panel;
                    control(panel,"Back");
                    check(field(panel,"imported")==null&&(firstLayer(panel)).rect().equals(resizedRect),"Back removed the saved HQ image");
                    state=66;ticks=0;
                }
                case 66->{
                    control(context().panel,"Options");state=67;ticks=0;
                }
                case 67->{
                    var panel=context().panel;
                    control(panel,"Clear artwork");
                    check(((PixelCanvas)field(panel,"canvas")).empty()&&layers(panel).isEmpty(),"Clear artwork did not clear the draft");
                    state=68;ticks=0;
                }
                case 68->{
                    var panel=context().panel;
                    control(panel,"Undo");
                    check(java.util.Arrays.equals(drawingBeforePngTest,((PixelCanvas)field(panel,"canvas")).pixels())
                            &&(firstLayer(panel)).rect().equals(resizedRect),"Undo did not restore cleared artwork");
                    pass("Import preview switches between HQ and LQ. Options removes or clears artwork, and Undo restores the previous draft");
                    var secondPng=new BufferedImage(16,8,BufferedImage.TYPE_INT_ARGB);
                    for(int y=0;y<8;y++)for(int x=0;x<16;x++)secondPng.setRGB(x,y,0xFF22CC44);
                    panel.beginImport(secondPng);state=77;ticks=0;
                }
                case 77->{
                    var panel=context().panel;
                    check(((Map<?,?>)field(panel,"imagePreviews")).size()==2,"Previewing a second HQ PNG hid the first");
                    secondPngRect=previewRect(panel);
                    int at=(int)field(panel,"canvasX"),top=(int)field(panel,"canvasY");
                    float scale=(float)field(panel,"canvasScale");
                    check(screenshotPixel(mc,at+(secondPngRect.x()+secondPngRect.width()/2.0)*scale,
                            top+(secondPngRect.y()+secondPngRect.height()/2.0)*scale,"two-hq-png-preview.png")==0x44CC22,
                            "Second HQ PNG was not drawn in the preview");
                    control(panel,"Place");
                    check(layers(panel).size()==2&&firstLayer(panel).rect().equals(resizedRect),"Placing a second HQ PNG replaced the first");
                    state=78;ticks=0;
                }
                case 78->{
                    control(context().panel,"Save");state=79;ticks=0;
                }
                case 79->{
                    var ctx=context();if(ctx.panel!=null)return;
                    var saved=ClientAssets.get(Artwork.read(ctx.book()).pages().get(0));
                    if(saved==null)return;
                    check(saved.asset().layers().size()==2&&saved.asset().layers().get(1).rect().equals(secondPngRect),
                            "The second HQ image was lost on save");
                    press("Draw L");state=80;ticks=0;
                }
                case 80->{
                    var panel=context().panel;if(panel==null||field(panel,"canvas")==null)return;
                    check(layers(panel).size()==2&&firstLayer(panel).source().pixel(0)==0x7F123456
                            &&layers(panel).get(1).source().pixel(0)==0xFF22CC44,"Reopening did not preserve both original images");
                    control(panel,"PNG 2 of 2");state=81;ticks=0;
                }
                case 81->{
                    var panel=context().panel;
                    control(panel,"Options");state=82;ticks=0;
                }
                case 82->{
                    var panel=context().panel;
                    control(panel,"Remove PNG");
                    check(layers(panel).size()==1&&firstLayer(panel).rect().equals(secondPngRect),
                            "Removing the selected first PNG affected the second PNG");
                    state=83;ticks=0;
                }
                case 83->{
                    var panel=context().panel;
                    control(panel,"Undo");
                    check(layers(panel).size()==2&&firstLayer(panel).rect().equals(resizedRect),"Undo did not restore both HQ PNGs");
                    pass("Two HQ PNGs preview together, survive saving and reopening, and can be removed independently");
                    state=30;ticks=0;
                }
                case 30->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    var canvas=(PixelCanvas)field(ctx.panel,"canvas");int[] pixels=canvas.pixels();
                    for(int y=0;y<9;y++)for(int x=0;x<114;x++)pixels[y*114+x]=0xFFAA3333;
                    canvas.replace(pixels);check(!(boolean)field(ctx.panel,"aboveText"),"Existing page should default below text");
                    control(ctx.panel,"Save");state=31;ticks=0;
                }
                case 31->{
                    var ctx=context();if(ctx.panel!=null)return;secondHash=Artwork.read(ctx.book()).pages().get(0);
                    if(ClientAssets.get(secondHash)==null){ticks=0;return;}
                    assertTextOrder(false,"order-below-editor.png");pass("Opaque scribble renders beneath real Scholar text in writable editor");
                    mc.setScreen(new InHandSpreadBookViewScreen(BookViewAccess.fromItem(mc.player.getMainHandItem()),0xFFFFFF,InteractionHand.MAIN_HAND));state=36;ticks=0;
                }
                case 36->{
                    assertTextOrder(false,"order-below-reader.png");pass("Below-text art leaves actual Scholar reader text visible");
                    mc.setScreen(new InHandSpreadBookEditScreen(mc.player.getMainHandItem(),InteractionHand.MAIN_HAND));press("Draw L");state=32;ticks=0;
                }
                case 32->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    control(ctx.panel,"Options");state=70;ticks=0;
                }
                case 70->{
                    var ctx=context();
                    control(ctx.panel,"Artwork: Below text");check((boolean)field(ctx.panel,"aboveText"),"Above text button failed");
                    state=71;ticks=0;
                }
                case 71->{
                    var ctx=context();
                    control(ctx.panel,"Undo");check(!(boolean)field(ctx.panel,"aboveText"),"Undo did not restore below text");
                    state=72;ticks=0;
                }
                case 72->{
                    var ctx=context();
                    control(ctx.panel,"Redo");check((boolean)field(ctx.panel,"aboveText"),"Redo did not restore above text");
                    control(ctx.panel,"Save");state=33;ticks=0;
                }
                case 33->{
                    var ctx=context();if(ctx.panel!=null)return;
                    check(Artwork.read(ctx.book()).isAboveText(0)&&secondHash.equals(Artwork.read(ctx.book()).pages().get(0)),"Order-only save lost flag or replaced asset");
                    assertTextOrder(true,"order-above-editor.png");pass("Above text toggle, Undo/Redo and Save cover actual editor glyphs without reuploading/replacing image asset");
                    press("Draw L");state=34;ticks=0;
                }
                case 34->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    check((boolean)field(ctx.panel,"aboveText"),"Saved above-text selection did not reopen");
                    control(ctx.panel,"Options");state=73;ticks=0;
                }
                case 73->{
                    var panel=context().panel;
                    control(panel,"Artwork: Above text");control(panel,"Save");state=35;ticks=0;
                }
                case 35->{
                    var ctx=context();if(ctx.panel!=null)return;
                    assertTextOrder(false,"order-switched-back.png");pass("Saved illustration reopens above text, then switches back below without modifying text");
                    press("Draw L");state=37;ticks=0;
                }
                case 37->{
                    var ctx=context();if(ctx.panel==null||field(ctx.panel,"canvas")==null)return;
                    control(ctx.panel,"Options");state=74;ticks=0;
                }
                case 74->{
                    var panel=context().panel;
                    control(panel,"Artwork: Below text");control(panel,"Save");state=38;ticks=0;
                }
                case 38->{
                    var ctx=context();if(ctx.panel!=null)return;
                    ((EditAccess)ctx.screen).illustrations$save(true,"Illustrated Test");mc.setScreen(null);state=7;ticks=0;
                }
            }
        }catch(Throwable error){
            complete=true;result.append("FAIL in phase ").append(state).append(": ").append(error).append('\n');
            Illustrations.LOG.error("SMOKE FAILURE",error);try{write();}catch(Exception ignored){}mc.stop();
        }
    }
}
