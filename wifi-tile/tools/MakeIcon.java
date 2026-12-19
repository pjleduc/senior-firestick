import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import javax.imageio.*; import java.io.*;
public class MakeIcon {
  static void draw(Graphics2D g,int w,int h,int cx,int cy,int r){
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g.setColor(new Color(0x1E6FD9)); g.fillRoundRect(0,0,w,h,w/6,w/6);
    g.setColor(Color.WHITE); g.setStroke(new BasicStroke(r/7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    for(int i=1;i<=3;i++){int rr=r*i/3; g.draw(new Arc2D.Double(cx-rr,cy-rr,2*rr,2*rr,45,90,Arc2D.OPEN));}
    int d=r/5; g.fillOval(cx-d/2,cy-d/2,d,d);
  }
  public static void main(String[] a) throws Exception {
    BufferedImage ic=new BufferedImage(192,192,BufferedImage.TYPE_INT_ARGB); draw(ic.createGraphics(),192,192,96,140,96); ImageIO.write(ic,"png",new File(a[0]));
    BufferedImage bn=new BufferedImage(320,180,BufferedImage.TYPE_INT_ARGB); Graphics2D g=bn.createGraphics(); draw(g,320,180,90,125,80);
    g.setFont(new Font("SansSerif",Font.BOLD,52)); g.drawString("Wi-Fi",160,108); ImageIO.write(bn,"png",new File(a[1]));
  }
}
