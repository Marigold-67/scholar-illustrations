package dev.marigold.illustrations.client;

import dev.marigold.illustrations.Artwork;
import dev.marigold.illustrations.AssetStore;
import dev.marigold.illustrations.Illustrations;
import dev.marigold.illustrations.PageAsset;
import dev.marigold.illustrations.PageCodec;
import dev.marigold.illustrations.RasterCodec;
import dev.marigold.illustrations.integration.SpreadAccess;
import io.github.mortuusars.scholar.client.gui.screen.view.BookViewAccess;
import io.github.mortuusars.scholar.client.gui.screen.view.InHandSpreadBookViewScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/** Exercises the normal reader and artwork requests with a full synthetic book. */
@EventBusSubscriber(modid=Illustrations.ID,value=Dist.CLIENT)
public final class BookOpeningSmoke {
    private enum Phase { START, JOIN, SUPPLY, OPEN, FIRST, LAST, WARM, DONE }
    private record Fixture(ItemStack book, Artwork artwork, long bytes) {}
    private static Phase phase=Phase.START;
    private static CompletableFuture<Fixture> build;
    private static Fixture fixture;
    private static Path serverAssets;
    private static long started, firstMs, lastMs;
    private static InHandSpreadBookViewScreen reader;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event){
        if(!Boolean.getBoolean("scholar_illustrations.smokeStress")||phase==Phase.DONE)return;
        Minecraft mc=Minecraft.getInstance();
        try{
            switch(phase){
                case START -> {
                    if(mc.screen instanceof AccessibilityOnboardingScreen){
                        mc.options.onboardAccessibility=false;
                        mc.options.save();
                        mc.setScreen(new TitleScreen());
                    }
                    if(!(mc.screen instanceof TitleScreen))return;
                    mc.options.renderDistance().set(2);
                    mc.options.simulationDistance().set(5);
                    mc.options.pauseOnLostFocus=false;
                    var settings=new LevelSettings("Full illustrated book test",GameType.CREATIVE,false,
                            Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("illustration-stress-"+System.currentTimeMillis(),
                            settings,new WorldOptions(42,false,false),registry->registry.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),new TitleScreen());
                    phase=Phase.JOIN;
                }
                case JOIN -> {
                    var server=mc.getSingleplayerServer();
                    if(server==null||mc.player==null)return;
                    var owner=mc.player.getUUID();
                    serverAssets=server.getWorldPath(LevelResource.ROOT).resolve("data/scholar_illustrations");
                    build=CompletableFuture.supplyAsync(()->{
                        try{
                            var store=new AssetStore(server);
                            ItemStack book=new ItemStack(Items.WRITABLE_BOOK);
                            book.set(DataComponents.WRITABLE_BOOK_CONTENT,WritableBookContent.EMPTY);
                            Artwork artwork=Artwork.read(book);
                            Random random=new Random(129);
                            long bytes=0;
                            for(int page=0;page<Artwork.MAX_PAGES;page++){
                                byte[] encoded=encodePage(random,page);
                                bytes+=encoded.length;
                                artwork=artwork.with(page,store.save(owner,encoded));
                            }
                            artwork.write(book);
                            return new Fixture(book,artwork,bytes);
                        }catch(IOException e){throw new java.io.UncheckedIOException(e);}
                    });
                    phase=Phase.SUPPLY;
                }
                case SUPPLY -> {
                    if(!build.isDone())return;
                    fixture=build.join();
                    var server=mc.getSingleplayerServer();
                    var owner=mc.player.getUUID();
                    server.execute(()->{
                        var player=server.getPlayerList().getPlayer(owner);
                        player.getInventory().setItem(0,fixture.book());
                        player.inventoryMenu.broadcastChanges();
                    });
                    phase=Phase.OPEN;
                }
                case OPEN -> {
                    if(Artwork.read(mc.player.getMainHandItem()).pages().size()!=100)return;
                    open(mc,Phase.FIRST);
                    check(reader.getPageCount()==100,"Art-only pages were omitted from the reader");
                }
                case FIRST -> {
                    checkDeadline();
                    if(!visible(mc,0))return;
                    firstMs=elapsedMillis();
                    check(loadedPages()==2,"Opening the book fetched artwork past the first spread");
                    check(reader.setSpread(49),"Could not jump to the last spread");
                    started=System.nanoTime();
                    phase=Phase.LAST;
                }
                case LAST -> {
                    checkDeadline();
                    if(!visible(mc,98)||!firstSpreadOnDisk(mc))return;
                    lastMs=elapsedMillis();
                    check(loadedPages()==4,"Jumping to the last spread fetched other pages");
                    // Set aside two files in this isolated test world to prove the reopen uses disk cache.
                    for(int page=0;page<2;page++){
                        Path source=serverAssets.resolve(hash(page)+".sia");
                        Files.move(source,source.resolveSibling(hash(page)+".warm-test"));
                    }
                    mc.setScreen(null);
                    ClientAssets.clear();
                    open(mc,Phase.WARM);
                }
                case WARM -> {
                    checkDeadline();
                    if(!visible(mc,0))return;
                    long warmMs=elapsedMillis();
                    check(loadedPages()==2,"Cached reopen loaded more than the first spread");
                    finish(mc,String.format(Locale.ROOT,
                            "PASS: 100 pages, 1600 HQ layers, %.1f MiB encoded using the normal server asset store.%n"
                            +"PASS: First spread cold %d ms, last spread cold %d ms, first spread disk-cache reopen %d ms.%n"
                            +"PASS: Only the two pages requested by each spread loaded, all visible layer colors rendered, "
                            +"and cached reopen worked with both server files unavailable.%n",
                            fixture.bytes()/1048576.0,firstMs,lastMs,warmMs));
                }
                case DONE -> {}
            }
        }catch(Throwable failure){
            Illustrations.LOG.error("Full illustrated book test failed in "+phase,failure);
            try{finish(mc,"FAIL: "+phase+" "+failure+"\n");}
            catch(IOException e){throw new java.io.UncheckedIOException(e);}
        }
    }

    private static byte[] encodePage(Random random,int page){
        int width=page<2||page>=98?256:128;
        int height=width/2;
        List<PageAsset.Layer> layers=new ArrayList<>();
        for(int layer=0;layer<PageAsset.MAX_LAYERS;layer++){
            int[] pixels=new int[width*height];
            for(int i=0;i<pixels.length;i++)pixels[i]=random.nextInt()|0xFF000000;
            for(int y=height*3/8;y<height*5/8;y++){
                Arrays.fill(pixels,y*width+width*3/8,y*width+width*5/8,color(layer));
            }
            layers.add(new PageAsset.Layer(new PageAsset.Source(width,height,pixels),rect(layer)));
        }
        return PageCodec.encode(new PageAsset(new int[RasterCodec.PIXELS],layers));
    }
    private static PageAsset.Rect rect(int layer){return new PageAsset.Rect(6+26*(layer%4),22+20*(layer/4),20,14);}
    private static int color(int layer){return 0xFF226600|(layer*13+48);}
    private static String hash(int page){return fixture.artwork().pages().get(page);}
    private static long loadedPages(){
        return fixture.artwork().pages().values().stream().filter(hash->ClientAssets.get(hash)!=null).count();
    }
    private static boolean firstSpreadOnDisk(Minecraft mc){
        var cache=mc.gameDirectory.toPath().resolve("cache/scholar_illustrations");
        return Files.isRegularFile(cache.resolve(hash(0)+".sia"))&&Files.isRegularFile(cache.resolve(hash(1)+".sia"));
    }
    private static boolean visible(Minecraft mc,int firstPage){
        var left=ClientAssets.get(hash(firstPage));
        var right=ClientAssets.get(hash(firstPage+1));
        if(left==null||right==null)return false;
        check(left.asset().layers().size()==16&&right.asset().layers().size()==16,"A loaded page lost HQ layers");
        SpreadAccess spread=(SpreadAccess)reader;
        double scale=mc.getWindow().getGuiScale();
        try(var screenshot=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            for(int side=0;side<2;side++){
                for(int layer=0;layer<PageAsset.MAX_LAYERS;layer++){
                    var rect=rect(layer);
                    int x=(int)((spread.illustrations$left()+(side==0?22:159)+rect.x()+rect.width()/2.0)*scale);
                    int y=(int)((spread.illustrations$top()+21+rect.y()+rect.height()/2.0)*scale);
                    int pixel=screenshot.getPixelRGBA(x,y);
                    int argb=(pixel&0xFF00FF00)|((pixel&0xFF)<<16)|((pixel>>>16)&0xFF);
                    if((argb&0xFFFFFF)!=(color(layer)&0xFFFFFF))return false;
                }
            }
        }
        return true;
    }
    private static void open(Minecraft mc,Phase next){
        reader=new InHandSpreadBookViewScreen(BookViewAccess.fromItem(mc.player.getMainHandItem()),0xFFFFFF,InteractionHand.MAIN_HAND);
        started=System.nanoTime();
        mc.setScreen(reader);
        phase=next;
    }
    private static long elapsedMillis(){return (System.nanoTime()-started)/1_000_000L;}
    private static void checkDeadline(){check(elapsedMillis()<15000,"The visible artwork did not render in 15 seconds");}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void finish(Minecraft mc,String result)throws IOException {
        phase=Phase.DONE;
        Files.writeString(mc.gameDirectory.toPath().resolve("smoke-stress-results.txt"),result);
        mc.stop();
    }
}
