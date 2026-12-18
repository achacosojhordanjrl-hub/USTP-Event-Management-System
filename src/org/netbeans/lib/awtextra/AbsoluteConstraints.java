package org.netbeans.lib.awtextra;
import java.awt.Dimension;
public class AbsoluteConstraints {
 public int x,y,width,height;
 public AbsoluteConstraints(int x,int y){this(x,y,-1,-1);} public AbsoluteConstraints(int x,int y,int width,int height){this.x=x;this.y=y;this.width=width;this.height=height;}
 public AbsoluteConstraints(int x,int y,Dimension d){this(x,y,d.width,d.height);}
}
