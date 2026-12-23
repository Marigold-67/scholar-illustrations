package dev.marigold.illustrations;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.*;

/** SIA1 stores drawings, SIA2 adds one HQ image, and SIA3 stores multiple HQ images. */
public final class PageCodec {
    public static final int MAX_BYTES=33*1024*1024;
    private static final int LAYER_HEADER_BYTES=12;
    private record LayerHeader(int width,int height,PageAsset.Rect rect){}
    private PageCodec(){}
    public static byte[] encode(PageAsset asset){
        byte[] drawing=RasterCodec.encode(asset.drawing());
        if(asset.layers().isEmpty())return drawing;
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream header=new DataOutputStream(bytes);
            boolean multiple=asset.layers().size()>1;
            header.write(new byte[]{'S','I','A',(byte)(multiple?3:2)});
            if(multiple)header.writeByte(asset.layers().size());
            for(var layer:asset.layers()){
                var source=layer.source();var rect=layer.rect();
                header.writeShort(source.width());header.writeShort(source.height());
                header.writeShort(rect.x());header.writeShort(rect.y());header.writeShort(rect.width());header.writeShort(rect.height());
            }
            Deflater deflater=new Deflater(6);
            try(var zip=new DeflaterOutputStream(bytes,deflater,16384)){
                DataOutputStream out=new DataOutputStream(zip);out.writeShort(drawing.length);out.write(drawing);
                byte[] block=new byte[16384];
                for(var layer:asset.layers())writeSource(out,layer.source(),block);
            }finally{deflater.end();}
            if(bytes.size()>MAX_BYTES)throw new IllegalArgumentException("Artwork exceeds 33 MiB");
            return bytes.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    public static PageAsset decode(byte[] bytes)throws IOException{
        if(bytes.length<4||bytes.length>MAX_BYTES||bytes[0]!='S'||bytes[1]!='I'||bytes[2]!='A')
            throw new IOException("Unsupported or oversized artwork");
        if(bytes[3]==1)return new PageAsset(RasterCodec.decode(bytes),List.of());
        if(bytes[3]!=2&&bytes[3]!=3)throw new IOException("Unsupported artwork format");
        int start=bytes[3]==3?5:4;
        if(bytes.length<=start)throw new IOException("Incomplete artwork header");
        int layerCount=bytes[3]==3?Byte.toUnsignedInt(bytes[4]):1;
        if(layerCount<1||layerCount>PageAsset.MAX_LAYERS)throw new IOException("Invalid HQ image count");
        int payloadStart=start+layerCount*LAYER_HEADER_BYTES;
        if(bytes.length<=payloadStart)throw new IOException("Incomplete artwork header");
        DataInputStream header=new DataInputStream(new ByteArrayInputStream(bytes,start,payloadStart-start));
        List<LayerHeader> layers=new ArrayList<>(layerCount);
        long imageBytes=0;
        for(int i=0;i<layerCount;i++){
            int width=header.readUnsignedShort(),height=header.readUnsignedShort();
            if(width<1||height<1||width>2048||height>2048)throw new IOException("Invalid high-resolution image dimensions");
            imageBytes+=4L*width*height;
            if(imageBytes>PageAsset.MAX_IMAGE_BYTES)throw new IOException("HQ image data exceeds the page limit");
            try{
                var rect=new PageAsset.Rect(header.readUnsignedShort(),header.readUnsignedShort(),header.readUnsignedShort(),header.readUnsignedShort());
                layers.add(new LayerHeader(width,height,rect));
            }catch(IllegalArgumentException e){throw new IOException(e.getMessage(),e);}
        }
        Inflater inflater=new Inflater();
        try{
            inflater.setInput(bytes,payloadStart,bytes.length-payloadStart);
            // Allocate only the size proved by the bounded dimensions and drawing-length field.
            byte[] length=inflate(inflater,2);int count=((length[0]&255)<<8)|(length[1]&255);
            if(count<6||count>RasterCodec.MAX_BYTES)throw new IOException("Invalid drawing length");
            int[] drawing=RasterCodec.decode(inflate(inflater,count));
            List<PageAsset.Layer> images=new ArrayList<>(layerCount);
            byte[] block=new byte[16384];
            for(var layer:layers){
                images.add(new PageAsset.Layer(readSource(inflater,layer.width(),layer.height(),block),layer.rect()));
            }
            if(inflater.inflate(new byte[1])!=0||!inflater.finished()||inflater.getRemaining()!=0)
                throw new IOException("Invalid artwork length or trailing data");
            return new PageAsset(drawing,images);
        }catch(DataFormatException e){throw new IOException("Malformed artwork compression",e);}
        finally{inflater.end();}
    }
    private static void writeSource(DataOutputStream out,PageAsset.Source source,byte[] block)throws IOException{
        int offset=0;
        for(int i=0;i<source.width()*source.height();i++){
            int c=source.pixel(i);block[offset++]=(byte)(c>>>24);block[offset++]=(byte)(c>>>16);
            block[offset++]=(byte)(c>>>8);block[offset++]=(byte)c;
            if(offset==block.length){out.write(block);offset=0;}
        }
        if(offset>0)out.write(block,0,offset);
    }
    private static PageAsset.Source readSource(Inflater inflater,int width,int height,byte[] block)throws IOException,DataFormatException{
        int[] pixels=new int[width*height];int index=0;
        while(index<pixels.length){
            int n=Math.min(block.length,(pixels.length-index)*4);inflateInto(inflater,block,n);
            for(int i=0;i<n;i+=4)pixels[index++]=((block[i]&255)<<24)|((block[i+1]&255)<<16)|((block[i+2]&255)<<8)|(block[i+3]&255);
        }
        return new PageAsset.Source(width,height,pixels);
    }
    private static byte[] inflate(Inflater inflater,int count)throws IOException,DataFormatException{
        byte[] result=new byte[count];inflateInto(inflater,result,count);return result;
    }
    private static void inflateInto(Inflater inflater,byte[] result,int count)throws IOException,DataFormatException{
        int offset=0;
        while(offset<count){int n=inflater.inflate(result,offset,count-offset);if(n==0)throw new IOException("Incomplete artwork");offset+=n;}
    }
}
