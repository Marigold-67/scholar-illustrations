package dev.marigold.illustrations;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import static org.junit.jupiter.api.Assertions.*;
class PageCodecTest {
    @Test void existingDrawingAssetsRemainByteCompatible()throws Exception{
        byte[] old=RasterCodec.encode(new Random(9).ints(RasterCodec.PIXELS).toArray());
        PageAsset read=PageCodec.decode(old);assertTrue(read.layers().isEmpty());assertArrayEquals(old,PageCodec.encode(read));
    }
    @Test void resizingPreservesOriginalDimensionsPixelsAndAlpha()throws Exception{
        int[] original=new Random(42).ints(512*256).toArray();original[0]=0x7F123456;
        var source=new PageAsset.Source(512,256,original);
        var first=new PageAsset(new int[RasterCodec.PIXELS],List.of(new PageAsset.Layer(source,new PageAsset.Rect(0,0,114,57))));
        byte[] old=PageCodec.encode(first);
        assertEquals(2,old[3]);
        PageAsset reopened=PageCodec.decode(old);
        assertArrayEquals(old,PageCodec.encode(reopened));
        var smaller=reopened.layers().getFirst().at(new PageAsset.Rect(72,82,40,20));
        PageAsset resized=PageCodec.decode(PageCodec.encode(new PageAsset(reopened.drawing(),List.of(smaller))));
        var layer=resized.layers().getFirst();
        assertEquals(512,layer.source().width());assertEquals(256,layer.source().height());
        for(int i=0;i<original.length;i++)assertEquals(original[i],layer.source().pixel(i));
        assertEquals(new PageAsset.Rect(72,82,40,20),layer.rect());
    }
    @Test void acceptsMaximumSourceDimensions()throws Exception{
        int[] pixels=new Random(821).ints(2048*2048).toArray();pixels[pixels.length-1]=0x83ABCDEF;
        var asset=new PageAsset(new int[RasterCodec.PIXELS],List.of(new PageAsset.Layer(new PageAsset.Source(2048,2048,pixels),new PageAsset.Rect(0,0,114,128))));
        byte[] encoded=PageCodec.encode(asset);assertTrue(encoded.length<=PageCodec.MAX_BYTES);
        assertEquals(0x83ABCDEF,PageCodec.decode(encoded).layers().getFirst().source().pixel(pixels.length-1));
    }
    @Test void rejectsInvalidDimensionsPlacementAndTrailingData()throws Exception{
        var asset=new PageAsset(new int[RasterCodec.PIXELS],List.of(new PageAsset.Layer(new PageAsset.Source(2,2,new int[4]),new PageAsset.Rect(0,0,2,2))));
        byte[] bytes=PageCodec.encode(asset),huge=bytes.clone();huge[4]=0x7F;huge[5]=(byte)0xFF;
        assertThrows(IOException.class,()->PageCodec.decode(huge));
        assertThrows(IOException.class,()->PageCodec.decode(Arrays.copyOf(bytes,bytes.length-1)));
        assertThrows(IOException.class,()->PageCodec.decode(Arrays.copyOf(bytes,bytes.length+1)));
        assertThrows(IllegalArgumentException.class,()->new PageAsset.Rect(100,0,20,20));
        assertThrows(IllegalArgumentException.class,()->new PageAsset.Source(2049,1,new int[2049]));
    }
    @Test void multipleHqImagesKeepTheirOrderAndIndependentPlacement()throws Exception{
        var first=new PageAsset.Layer(new PageAsset.Source(2,1,new int[]{0xFFAA1122,0x9900EE33}),new PageAsset.Rect(3,4,50,25));
        var second=new PageAsset.Layer(new PageAsset.Source(1,2,new int[]{0xAA0022FF,0xFFBB8310}),new PageAsset.Rect(20,19,25,50));
        var asset=new PageAsset(new int[RasterCodec.PIXELS],List.of(first,second));
        byte[] encoded=PageCodec.encode(asset);
        assertEquals(3,encoded[3]);
        var loaded=PageCodec.decode(encoded).layers();
        assertEquals(List.of(first.rect(),second.rect()),loaded.stream().map(PageAsset.Layer::rect).toList());
        assertEquals(first.source().pixel(1),loaded.getFirst().source().pixel(1));
        assertEquals(second.source().pixel(0),loaded.getLast().source().pixel(0));
        byte[] tooMany=encoded.clone();
        tooMany[4]=(byte)(PageAsset.MAX_LAYERS+1);
        assertThrows(IOException.class,()->PageCodec.decode(tooMany));
    }
    @Test void extraInflatedPixelsAreRejected()throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();var header=new DataOutputStream(bytes);
        header.write(new byte[]{'S','I','A',2});for(int n:new int[]{1,1,0,0,1,1})header.writeShort(n);
        try(var out=new DataOutputStream(new DeflaterOutputStream(bytes))){
            byte[] drawing=RasterCodec.encode(new int[RasterCodec.PIXELS]);out.writeShort(drawing.length);out.write(drawing);out.write(new byte[1024*1024]);
        }
        assertThrows(IOException.class,()->PageCodec.decode(bytes.toByteArray()));
    }
}
