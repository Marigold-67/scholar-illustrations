package dev.marigold.illustrations;

import java.util.List;

/** Pixel drawing plus independently positioned lossless images, back to front. */
public record PageAsset(int[] drawing, List<Layer> layers) {
    public static final int MAX_LAYERS=16;
    public static final long MAX_IMAGE_BYTES=32L*1024*1024;

    public PageAsset {
        if(drawing.length!=RasterCodec.PIXELS)throw new IllegalArgumentException("Wrong drawing dimensions");
        layers=List.copyOf(layers);
        if(layers.size()>MAX_LAYERS||imageBytes(layers)>MAX_IMAGE_BYTES)
            throw new IllegalArgumentException("Too many HQ images or too much image data on this page");
        drawing=drawing.clone();
    }
    @Override public int[] drawing(){return drawing.clone();}
    public record Rect(int x,int y,int width,int height){
        public Rect {
            if(x<0||y<0||width<1||height<1||x>114-width||y>128-height)
                throw new IllegalArgumentException("Image must fit inside the page");
        }
    }
    public record Layer(Source source,Rect rect) {
        public Layer {if(source==null||rect==null)throw new IllegalArgumentException("Incomplete image layer");}
        public Layer at(Rect placement){return new Layer(source,placement);}
    }
    public static final class Source {
        private final int width,height;
        private final int[] pixels;
        public Source(int width,int height,int[] pixels){
            if(width<1||height<1||width>2048||height>2048||pixels.length!=(long)width*height)
                throw new IllegalArgumentException("Maximum image dimensions: 2048 x 2048");
            this.width=width;this.height=height;this.pixels=pixels.clone();
        }
        public int width(){return width;}
        public int height(){return height;}
        public int pixel(int index){return pixels[index];}
        public long bytes(){return (long)pixels.length*4;}
    }
    public static long imageBytes(List<Layer> layers){return layers.stream().mapToLong(layer->layer.source().bytes()).sum();}
    public long decodedBytes(){return RasterCodec.PIXELS*4L+imageBytes(layers);}
}
