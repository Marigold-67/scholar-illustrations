package dev.marigold.illustrations;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class PageHistoryTest {
    @org.junit.jupiter.api.Test void undoAndRedoRestoreTextOrder(){
        var history=new PageHistory();int[] drawing=new int[RasterCodec.PIXELS];drawing[0]=0xFF123456;
        history.checkpoint(drawing,List.of(),false);
        var undone=history.undo(drawing,List.of(),true);org.junit.jupiter.api.Assertions.assertFalse(undone.aboveText());
        var redone=history.redo(undone.drawing(),undone.layers(),undone.aboveText());
        org.junit.jupiter.api.Assertions.assertTrue(redone.aboveText());org.junit.jupiter.api.Assertions.assertArrayEquals(drawing,redone.drawing());
    }
    @Test void undoAndRedoRestorePlacementWithoutResamplingTheSource(){
        var source=new PageAsset.Source(200,100,new int[20000]);
        var original=new PageAsset.Layer(source,new PageAsset.Rect(0,0,100,50));
        var moved=original.at(new PageAsset.Rect(60,60,40,20));int[] drawing=new int[RasterCodec.PIXELS];
        var extra=original.at(new PageAsset.Rect(30,0,45,20));
        PageHistory history=new PageHistory();history.checkpoint(drawing,List.of(original,extra),false);
        var undo=history.undo(drawing,List.of(moved,extra),false);
        assertEquals(List.of(original,extra),undo.layers());
        assertSame(source,undo.layers().getFirst().source());
        assertEquals(List.of(moved,extra),history.redo(undo.drawing(),undo.layers(),false).layers());
    }
}
