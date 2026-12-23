package dev.marigold.illustrations;
import java.util.*;

/** Undo snapshots share immutable source pixels; both snapshot count and retained bytes are bounded. */
public final class PageHistory {
    public record State(int[] drawing,List<PageAsset.Layer> layers,boolean aboveText){}
    private final ArrayDeque<State> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    public void checkpoint(int[] drawing,List<PageAsset.Layer> layers,boolean aboveText){
        undo.addLast(new State(drawing.clone(),List.copyOf(layers),aboveText));redo.clear();trim();
    }
    public boolean canUndo(){return !undo.isEmpty();}
    public boolean canRedo(){return !redo.isEmpty();}
    public State undo(int[] current,List<PageAsset.Layer> layers,boolean aboveText){
        if(undo.isEmpty())return null;
        State state=undo.removeLast();
        redo.addLast(new State(current.clone(),List.copyOf(layers),aboveText));trim();
        return state;
    }
    public State redo(int[] current,List<PageAsset.Layer> layers,boolean aboveText){
        if(redo.isEmpty())return null;
        State state=redo.removeLast();
        undo.addLast(new State(current.clone(),List.copyOf(layers),aboveText));trim();
        return state;
    }
    private void trim(){
        while(undo.size()+redo.size()>40||bytes()>64L*1024*1024){
            if(!undo.isEmpty())undo.removeFirst();
            else redo.removeFirst();
        }
    }
    private long bytes(){
        Set<PageAsset.Source> sources=Collections.newSetFromMap(new IdentityHashMap<>());
        long total=(long)(undo.size()+redo.size())*RasterCodec.PIXELS*4;
        for(State s:undo)for(var layer:s.layers)sources.add(layer.source());
        for(State s:redo)for(var layer:s.layers)sources.add(layer.source());
        for(var source:sources)total+=source.bytes();return total;
    }
}
