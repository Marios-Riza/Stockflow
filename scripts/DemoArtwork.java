import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

// Original, fictional catalog illustrations. No downloaded photos or external dependencies.
public class DemoArtwork {
    static final Color DARK = new Color(27,42,52), EDGE = new Color(65,83,94);
    static Graphics2D g;
    static Color accent;
    static void rect(int x,int y,int w,int h,int r,Color c) {
        g.setColor(c); g.fillRoundRect(x,y,w,h,r,r);
    }
    static void oval(int x,int y,int w,int h,Color c) { g.setColor(c); g.fillOval(x,y,w,h); }
    static void line(int x,int y,int x2,int y2,Color c,int width) {
        g.setColor(c); g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)); g.drawLine(x,y,x2,y2);
    }
    static void polygon(int[] x,int[] y,Color c) { g.setColor(c); g.fillPolygon(x,y,x.length); }
    static void screen(int x,int y,int w,int h) {
        rect(x,y,w,h,16,DARK);
        g.setPaint(new GradientPaint(x,y,accent,x+w,y+h,new Color(22,39,57)));
        g.fillRoundRect(x+8,y+8,w-16,h-19,9,9);
        g.setColor(new Color(255,255,255,38));
        g.fill(new Ellipse2D.Double(x+w*.33,y+12,w*.48,h*.65));
        g.setColor(new Color(255,255,255,80));
        g.fill(new Arc2D.Double(x+w*.12,y+h*.14,w*.76,h*.7,15,160,Arc2D.OPEN));
        oval(x+w/2-3,y+3,6,6,EDGE);
    }
    static void laptop() {
        screen(140,106,360,235);
        polygon(new int[]{140,500,553,87},new int[]{329,329,382,382},new Color(118,138,149));
        polygon(new int[]{158,481,510,130},new int[]{340,340,364,364},DARK);
        for(int row=0;row<3;row++) for(int k=0;k<15;k++)
            rect(151+k*23-row*3,343+row*6,17,4,2,EDGE);
        rect(279,367,82,10,5,new Color(166,181,187));
        rect(87,381,466,8,7,EDGE);
    }
    static void monitor() {
        screen(116,102,408,251); rect(304,347,32,55,7,EDGE);
        rect(245,397,150,14,10,DARK);
    }
    static void tower(int id) {
        rect(200,95,238,310,24,DARK);
        rect(216,112,166,274,13,new Color(42,59,68));
        rect(389,115,31,264,7,EDGE);
        for(int k=0;k<2;k++){
            oval(251,139+k*108,92,92,accent);
            oval(259,147+k*108,76,76,DARK);
            for(int j=0;j<6;j++){
                double a=j*Math.PI/3; oval(292+(int)(24*Math.cos(a))-9,185+k*108+(int)(24*Math.sin(a))-9,18,18,EDGE);
            }
            oval(281,169+k*108,32,32,accent);
        }
        oval(399,128,10,10,new Color(182,238,213));
    }
    static void keyboard(int x,int y,int w) {
        rect(x,y,w,124,18,DARK);
        int cols=14, step=(w-30)/cols;
        for(int row=0;row<4;row++) for(int col=0;col<cols;col++)
            rect(x+15+col*step,y+12+row*22,step-4,17,4,(row==0 && col%3==0)?accent:EDGE);
        rect(x+w/3,y+101,w/3,10,5,new Color(130,150,159));
    }
    static void mouse(int x,int y) {
        rect(x,y,125,190,67,DARK);
        line(x+62,y+12,x+62,y+69,EDGE,3);
        rect(x+53,y+30,18,37,8,accent);
        line(x+12,y+82,x+112,y+82,EDGE,3);
    }
    static void router(int id) {
        rect(145,230,350,104,20,DARK);
        if(id!=23) for(int i=0;i<4;i++) line(176+i*94,235,156+i*108,130,EDGE,13);
        for(int i=0;i<6;i++) oval(181+i*49,292,9,9,i%2==0?accent:new Color(156,212,190));
        if(id==24) for(int i=0;i<8;i++) rect(168+i*39,251,29,20,3,EDGE);
        rect(156,331,329,8,6,EDGE);
    }
    static void drive(int id) {
        if(id==30||id==31) {
            rect(109,196,422,105,14,new Color(31,83,73));
            for(int i=0;i<3;i++) rect(151+i*105,213,83,65,6,DARK);
            for(int i=0;i<13;i++) rect(510,201+i*7,16,5,1,new Color(218,178,89));
            oval(117,237,14,14,new Color(188,209,204));
        } else if(id==33||id==34) {
            rect(190,192,226,105,14,DARK); rect(414,211,61,65,5,EDGE);
            for(int i=0;i<3;i++) rect(429+i*12,221,6,16,2,new Color(214,176,83));
            rect(213,212,142,8,4,accent);
        } else {
            rect(172,144,296,216,25,DARK);
            rect(185,157,270,190,20,EDGE);
            for(int i=0;i<12;i++) line(202,177+i*13,437,177+i*13,new Color(52,68,78),2);
            rect(215,218,210,48,9,DARK); rect(236,234,95,7,4,accent);
            oval(427,324,9,9,new Color(174,240,217));
        }
    }
    static void accessory(int id) {
        switch(id) {
            case 35 -> {
                rect(132,207,376,102,22,EDGE); rect(143,216,354,82,15,DARK);
                for(int i=0;i<5;i++) rect(163+i*65,248,44,18,4,accent);
                line(508,258,557,258,DARK,12); line(557,258,557,180,DARK,12);
            }
            case 36 -> {
                rect(232,150,177,190,26,DARK);
                rect(265,133,20,37,3,EDGE); rect(355,133,20,37,3,EDGE);
                rect(287,302,66,21,5,accent);
            }
            case 37 -> {
                polygon(new int[]{170,474,437,205},new int[]{175,175,300,300},EDGE);
                line(205,300,165,386,EDGE,17); line(437,300,477,386,EDGE,17);
                line(165,386,477,386,DARK,15);
                for(int i=0;i<4;i++) rect(232+i*49,194,27,83,7,DARK);
            }
            case 38 -> {
                rect(155,166,330,229,32,DARK); rect(263,133,114,55,24,EDGE);
                rect(167,196,306,177,24,EDGE); rect(192,271,256,80,14,DARK);
                line(200,260,440,260,accent,5);
            }
            case 39 -> tower(id);
            default -> {
                g.setColor(DARK); g.setStroke(new BasicStroke(14));
                g.draw(new Ellipse2D.Double(198,126,244,244));
                g.draw(new Ellipse2D.Double(219,147,202,202));
                line(208,190,136,190,DARK,14); line(430,312,506,312,DARK,14);
                rect(109,174,42,32,6,EDGE); rect(501,296,42,32,6,EDGE);
            }
        }
    }
    static void misc(int id) {
        if(id==15||id==16) mouse(257,150);
        else if(id==19) {
            rect(203,174,234,122,55,DARK); oval(276,190,88,88,EDGE);
            oval(290,204,60,60,accent); oval(304,218,32,32,DARK);
            rect(280,289,80,51,9,EDGE);
        } else if(id==20) {
            rect(264,116,112,205,50,DARK);
            for(int i=0;i<10;i++) line(280,140+i*13,360,140+i*13,EDGE,3);
            rect(307,315,26,71,7,EDGE); rect(242,380,156,15,7,DARK);
        } else if(id==18||id==21) {
            rect(109,153,422,231,20,DARK);
            if(id==18) { keyboard(130,181,290); mouse(444,202); }
            else { rect(124,168,392,201,14,EDGE); line(145,343,494,343,accent,3); }
        } else keyboard(109,185,422);
    }
    public static void main(String[] args) throws Exception {
        Path dir=Path.of(args[0]); Files.createDirectories(dir);
        for(int id=1;id<=40;id++) {
            BufferedImage image=new BufferedImage(640,480,BufferedImage.TYPE_INT_RGB);
            g=image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            accent=Color.getHSBColor((0.52f+id*0.047f)%1f,0.42f,0.72f);
            g.setPaint(new GradientPaint(0,0,new Color(248,250,250),640,480,new Color(213,229,228)));
            g.fillRect(0,0,640,480);
            oval(95,375,450,47,new Color(180,198,200,100));
            if(id<=7) { if(id==3||id==4||id==5) tower(id); else laptop(); }
            else if(id<=13) monitor();
            else if(id<=21) misc(id);
            else if(id<=27) { if(id==25) drive(33); else if(id==26) accessory(40); else router(id); }
            else if(id<=34) drive(id);
            else accessory(id);
            g.dispose();
            if(!ImageIO.write(image,"png",dir.resolve(String.format("DEMO-%03d.png",id)).toFile()))
                throw new IllegalStateException("PNG encoder missing");
        }
    }
}
