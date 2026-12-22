import java.nio.*;import java.nio.file.*;import java.lang.reflect.*;
public class FileChannelCheck{static ByteBuffer b(String s){return ByteBuffer.wrap(s.getBytes());}
public static void main(String[] a)throws Exception{Class<?> c=Class.forName("net.lax1dude.eaglercraft.v1_8.teavmcompat.java.nio.channels.TFileChannel");Method o=c.getMethod("open",Path.class,OpenOption[].class);
Path p=Path.of("/tmp/fc.bin");Files.deleteIfExists(p);var S=StandardOpenOption.values();
var f=(java.nio.channels.SeekableByteChannel)o.invoke(null,p,new OpenOption[]{StandardOpenOption.CREATE,StandardOpenOption.READ,StandardOpenOption.WRITE});
Method w=c.getMethod("write",ByteBuffer.class,long.class),r=c.getMethod("read",ByteBuffer.class,long.class),fo=c.getMethod("force",boolean.class);
w.setAccessible(true);r.setAccessible(true);fo.setAccessible(true);
w.invoke(f,b("hello"),8192L);w.invoke(f,b("AB"),0L);ck(f.size()==8197);ck(Files.size(p)==0);fo.invoke(f,true);ck(Files.size(p)==8197);
ByteBuffer d=ByteBuffer.allocate(10);ck((int)r.invoke(f,d,8192L)==5);ck((int)r.invoke(f,ByteBuffer.allocate(1),9000L)==-1);
f.truncate(1);w.invoke(f,b("Z"),3L);f.close();ck(java.util.Arrays.equals(Files.readAllBytes(p),new byte[]{'A',0,0,'Z'}));ck(!f.isOpen());
try{o.invoke(null,Path.of("/tmp/none.bin"),new OpenOption[]{StandardOpenOption.READ});ck(false);}catch(InvocationTargetException e){ck(e.getCause() instanceof NoSuchFileException);}
System.out.println("file channel: "+n+" checks passed");}static int n;static void ck(boolean b){if(!b)throw new AssertionError("check "+(n+1));n++;}}
