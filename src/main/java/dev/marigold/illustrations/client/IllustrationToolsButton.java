package dev.marigold.illustrations.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

final class IllustrationToolsButton extends Button {
    private static final String[] PENCIL={
            "..............",
            "..........ORO.",
            ".........ORRR.",
            "........OMRRO.",
            ".......OHRMO..",
            "......OHYDO...",
            ".....OHYDO....",
            "....OHYDO.....",
            "...OHYDO......",
            "..OWWDO.......",
            "..KWWO........",
            ".KKKO.........",
            ".KK...........",
            ".............."
    };
    private final BooleanSupplier expanded;
    IllustrationToolsButton(int x,int y,OnPress onPress,BooleanSupplier expanded){
        super(x,y,20,20,Component.literal("Illustration tools"),onPress,DEFAULT_NARRATION);
        this.expanded=expanded;
    }
    @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        int x=getX(),y=getY();
        boolean highlighted=expanded.getAsBoolean()||isHoveredOrFocused();
        g.fill(x+1,y,x+19,y+20,0xFF312019);
        g.fill(x,y+1,x+20,y+19,0xFF312019);
        g.fill(x+1,y+2,x+19,y+18,highlighted?0xFF9C6846:0xFF684631);
        g.fill(x+2,y+2,x+18,y+3,highlighted?0xFFF4D28E:0xFFA87850);
        g.fill(x+2,y+17,x+18,y+18,0xFF4A3024);
        for(int row=0;row<PENCIL.length;row++){
            for(int col=0;col<PENCIL[row].length();col++){
                int shade=switch(PENCIL[row].charAt(col)){
                    case 'O'->0xFF2D201B;
                    case 'K'->0xFF332E34;
                    case 'W'->0xFFFFDC9E;
                    case 'H'->0xFFFFE08D;
                    case 'Y'->0xFFE9AC48;
                    case 'D'->0xFFBB7938;
                    case 'M'->0xFFE3CAC3;
                    case 'R'->0xFFE48A91;
                    default->0;
                };
                if(shade!=0)g.fill(x+3+col,y+3+row,x+4+col,y+4+row,shade);
            }
        }
    }
}
