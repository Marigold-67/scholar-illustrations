package dev.marigold.illustrations.client;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.marigold.illustrations.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntUnaryOperator;

final class ClientAssets {
    record Image(ResourceLocation texture,List<ResourceLocation> imageTextures,PageAsset asset){
        int[] pixels(){return asset.drawing();}
        void draw(GuiGraphics g,int x,int y,int scale){
            RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
            for(int i=0;i<asset.layers().size();i++){
                drawLayer(g,imageTextures.get(i),asset.layers().get(i),x,y,scale);
            }
            g.blit(texture,x,y,114*scale,128*scale,0,0,114,128,114,128);
            RenderSystem.disableBlend();
        }
    }
    static void drawLayer(GuiGraphics g,ResourceLocation texture,PageAsset.Layer layer,int x,int y,int scale){
        var r=layer.rect();var s=layer.source();
        g.blit(texture,x+r.x()*scale,y+r.y()*scale,r.width()*scale,r.height()*scale,0,0,s.width(),s.height(),s.width(),s.height());
    }
    private static final Minecraft MC=Minecraft.getInstance();
    private static final LinkedHashMap<String,Image> images=new LinkedHashMap<>(32,.75f,true);
    private static final Set<String> tried=new HashSet<>(),loading=new HashSet<>();
    private static final Path ROOT=MC.gameDirectory.toPath().resolve("cache/scholar_illustrations");
    private static long decodedBytes;
    private static int writes;
    private static long epoch;
    private record Prepared(PageAsset asset,List<NativeImage> textures){
        void close(){textures.forEach(NativeImage::close);}
    }

    static boolean loading(String hash){return loading.contains(hash);}
    static int pending(){return loading.size();}
    static Image get(String hash){return images.get(hash);}
    static boolean checkDisk(String hash){
        if(!RasterCodec.validHash(hash)||!tried.add(hash))return false;
        Path file=ROOT.resolve(hash+".sia");
        loadAsync(hash,()->Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&Files.size(file)<=PageCodec.MAX_BYTES
                ?Files.readAllBytes(file):null,false,()->{});
        return true;
    }
    private interface Bytes {byte[] read()throws IOException;}
    static void accept(String hash,byte[] bytes,Runnable failure){
        loadAsync(hash,()->bytes,true,failure);
    }
    private static void loadAsync(String hash,Bytes input,boolean write,Runnable failure){
        if(!loading.add(hash))return;long generation=epoch;
        CompletableFuture.runAsync(()->{
            byte[] bytes;
            Prepared prepared;
            try{
                bytes=input.read();
                if(bytes==null){MC.execute(()->complete(hash,generation,null,false,failure));return;}
                if(bytes.length>PageCodec.MAX_BYTES||!RasterCodec.validHash(hash)||!RasterCodec.hash(bytes).equals(hash))throw new IOException("Artwork checksum mismatch");
                prepared=prepare(PageCodec.decode(bytes));
            }catch(Exception e){
                MC.execute(()->complete(hash,generation,null,true,failure));
                return;
            }
            // Let the reader display the artwork while the disk cache is updated.
            MC.execute(()->complete(hash,generation,prepared,false,failure));
            if(write)try{writeDisk(hash,bytes);}catch(IOException ignored){}
        });
    }
    private static Prepared prepare(PageAsset asset){
        List<NativeImage> textures=new ArrayList<>();
        try{
            int[] drawing=asset.drawing();
            textures.add(pixels(114,128,i->drawing[i]));
            for(var layer:asset.layers()){
                var source=layer.source();
                textures.add(pixels(source.width(),source.height(),source::pixel));
            }
            return new Prepared(asset,textures);
        }catch(RuntimeException e){
            textures.forEach(NativeImage::close);
            throw e;
        }
    }
    private static void complete(String hash,long generation,Prepared prepared,boolean error,Runnable failure){
        if(epoch!=generation){
            if(prepared!=null)prepared.close();
            return;
        }
        loading.remove(hash);
        if(prepared==null){
            if(error)failure.run();
            return;
        }
        evict(hash);
        var asset=prepared.asset();
        decodedBytes+=asset.decodedBytes();
        // Make room before uploading GPU textures, keeping space for both visible pages.
        while(images.size()>=32||decodedBytes>2*(PageAsset.MAX_IMAGE_BYTES+RasterCodec.PIXELS*4L)){
            String oldest=images.keySet().iterator().next();evict(oldest);tried.remove(oldest);
        }
        String prefix="cached/"+hash;
        ResourceLocation texture=register(prefix+"/drawing",prepared.textures().getFirst(),false);
        List<ResourceLocation> layers=new ArrayList<>(asset.layers().size());
        for(int i=0;i<asset.layers().size();i++)layers.add(register(prefix+"/image/"+i,prepared.textures().get(i+1),true));
        images.put(hash,new Image(texture,List.copyOf(layers),asset));
    }
    static ResourceLocation upload(String path,int width,int height,IntUnaryOperator pixels,boolean smooth){
        return register(path,pixels(width,height,pixels),smooth);
    }
    private static NativeImage pixels(int width,int height,IntUnaryOperator pixels){
        NativeImage nativeImage=new NativeImage(width,height,true);
        try{
            for(int y=0;y<height;y++)for(int x=0;x<width;x++){
                int c=pixels.applyAsInt(y*width+x);nativeImage.setPixelRGBA(x,y,(c&0xFF00FF00)|((c>>>16)&255)|((c&255)<<16));
            }
            return nativeImage;
        }catch(RuntimeException e){
            nativeImage.close();
            throw e;
        }
    }
    private static ResourceLocation register(String path,NativeImage nativeImage,boolean smooth){
        ResourceLocation id=ResourceLocation.fromNamespaceAndPath(Illustrations.ID,path);
        DynamicTexture texture=new DynamicTexture(nativeImage);texture.setFilter(smooth,false);
        MC.getTextureManager().register(id,texture);return id;
    }
    private static synchronized void writeDisk(String hash,byte[] bytes)throws IOException{
        Files.createDirectories(ROOT);
        Path temp=Files.createTempFile(ROOT,"artwork-",".tmp");
        try{
            Files.write(temp,bytes);
            Path file=ROOT.resolve(hash+".sia");
            try{Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
        if(bytes.length>1024*1024||writes++%32==0)trim();
    }
    private static void trim()throws IOException{
        List<Path> ordered;try(var stream=Files.list(ROOT)){ordered=new ArrayList<>(stream.filter(p->p.getFileName().toString().matches("[0-9a-f]{64}\\.sia")).toList());}
        ordered.sort(Comparator.comparingLong(p->{try{return Files.getLastModifiedTime(p).toMillis();}catch(IOException e){return 0L;}}));
        long total=0;for(Path p:ordered)total+=Files.size(p);
        for(Path p:ordered){if(total<=64L*1024*1024)break;long n=Files.size(p);Files.deleteIfExists(p);total-=n;}
    }
    private static void evict(String hash){
        Image removed=images.remove(hash);if(removed==null)return;decodedBytes-=removed.asset.decodedBytes();
        MC.getTextureManager().release(removed.texture);
        for(var texture:removed.imageTextures)MC.getTextureManager().release(texture);
    }
    static void clear(){epoch++;for(String hash:new ArrayList<>(images.keySet()))evict(hash);tried.clear();loading.clear();}
}
