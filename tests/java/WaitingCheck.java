import java.util.concurrent.*;
public class WaitingCheck{static int n;static void ck(boolean b){if(!b)throw new AssertionError("check "+(n+1));n++;}
static Object mk(String c,Object... a)throws Exception{for(var k:Class.forName("net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent."+c).getConstructors())if(k.getParameterCount()==a.length)try{return k.newInstance(a);}catch(IllegalArgumentException e){}throw new Error(c);}
static Object call(Object o,String m,Object... a)throws Exception{for(var k:o.getClass().getMethods())if(k.getName().equals(m)&&k.getParameterCount()==a.length)try{k.setAccessible(true);return k.invoke(o,a);}catch(IllegalArgumentException e){}catch(java.lang.reflect.InvocationTargetException e){if(e.getCause() instanceof Exception x)throw x;throw e;}throw new Error(m);}
interface R{void r()throws Exception;}static void later(R r){new Thread(()->{try{Thread.sleep(60);r.r();}catch(Exception e){e.printStackTrace();}}).start();}
public static void main(String[] a)throws Exception{
Object f=mk("TCompletableFuture");later(()->call(f,"complete","x"));ck(call(f,"join").equals("x"));ck(call(f,"getNow","y").equals("x"));
Object f2=mk("TCompletableFuture");try{call(f2,"get",30L,TimeUnit.MILLISECONDS);ck(false);}catch(Exception e){ck(e.getClass().getSimpleName().equals("TTimeoutException"));}
later(()->call(f2,"completeExceptionally",new RuntimeException("q")));try{call(f2,"get");ck(false);}catch(ExecutionException e){ck(e.getCause().getMessage().equals("q"));}
Object l=mk("TCountDownLatch",1);later(()->call(l,"countDown"));call(l,"await");ck(true);
Object q=mk("TLinkedBlockingQueue");ck(call(q,"poll",20L,TimeUnit.MILLISECONDS)==null);later(()->call(q,"offer","z"));ck(call(q,"take").equals("z"));
Object s=mk("TSemaphore",0);later(()->call(s,"release"));call(s,"acquire");ck((int)call(s,"availablePermits")==0);
System.out.println("waiting: "+n+" checks passed");}}
