package forms;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import javax.swing.*;
import java.util.function.Consumer;

/** Webcam QR scanner. Add webcam-capture and ZXing core JARs to the project Libraries. */
public final class CameraQRScanner {
 private CameraQRScanner(){}
 public static void open(Window owner,Consumer<String> onDecoded){
  try{
   Class<?> webcamClass=Class.forName("com.github.sarxos.webcam.Webcam");
   Object webcam=webcamClass.getMethod("getDefault").invoke(null);
   if(webcam==null)throw new IllegalStateException("No webcam was detected.");
   webcamClass.getMethod("open").invoke(webcam);
   JDialog dialog=new JDialog(owner,"Scan Attendance QR Code",Dialog.ModalityType.APPLICATION_MODAL);
   JLabel preview=new JLabel("Starting camera...",SwingConstants.CENTER);preview.setPreferredSize(new Dimension(480,360));
   dialog.add(preview);dialog.pack();dialog.setLocationRelativeTo(owner);
   Timer timer=new Timer(180,null);
   timer.addActionListener(ev->{
    try{
     BufferedImage image=(BufferedImage)webcamClass.getMethod("getImage").invoke(webcam);
     if(image==null)return;preview.setIcon(new ImageIcon(image));preview.setText("");
     String decoded=decode(image);
     if(decoded!=null&&!decoded.isBlank()){timer.stop();onDecoded.accept(decoded);dialog.dispose();}
    }catch(Exception ex){timer.stop();dialog.dispose();JOptionPane.showMessageDialog(owner,"Camera scan error: "+root(ex).getMessage());}
   });
   dialog.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){timer.stop();try{webcamClass.getMethod("close").invoke(webcam);}catch(Exception ignored){}}});
   timer.start();dialog.setVisible(true);
  }catch(ClassNotFoundException ex){JOptionPane.showMessageDialog(owner,"Camera QR scanning needs webcam-capture and ZXing core JARs. Add them to NetBeans Libraries, then restart the application.");}
  catch(Exception ex){JOptionPane.showMessageDialog(owner,"Unable to start camera: "+root(ex).getMessage());}
 }
 private static Throwable root(Throwable e){while(e.getCause()!=null)e=e.getCause();return e;}
 private static String decode(BufferedImage image){
  try{
   int w=image.getWidth(),h=image.getHeight();int[] pixels=image.getRGB(0,0,w,h,null,0,w);
   Class<?> lum=Class.forName("com.google.zxing.LuminanceSource");
   Class<?> rgb=Class.forName("com.google.zxing.RGBLuminanceSource");
   Object source=rgb.getConstructor(int.class,int.class,int[].class).newInstance(w,h,pixels);
   Class<?> bin=Class.forName("com.google.zxing.Binarizer");
   Class<?> hybrid=Class.forName("com.google.zxing.common.HybridBinarizer");
   Object binarizer=hybrid.getConstructor(lum).newInstance(source);
   Class<?> bitmap=Class.forName("com.google.zxing.BinaryBitmap");
   Object bb=bitmap.getConstructor(bin).newInstance(binarizer);
   Class<?> reader=Class.forName("com.google.zxing.MultiFormatReader");
   Object r=reader.getDeclaredConstructor().newInstance();
   Object result=reader.getMethod("decode",bitmap).invoke(r,bb);
   return (String)result.getClass().getMethod("getText").invoke(result);
  }catch(Exception ex){return null;}
 }
}
