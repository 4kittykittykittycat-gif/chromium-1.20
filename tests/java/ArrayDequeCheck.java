import java.util.*;
public class ArrayDequeCheck{public static void main(String[] a)throws Exception{Random r=new Random(5);int bad=0;
for(int t=0;t<20000;t++){var c=Class.forName("org.teavm.classlib.java.util.TArrayDeque").getConstructor(int.class).newInstance(1+r.nextInt(8));
var m=c.getClass();var add=m.getMethod("addLast",Object.class);var addF=m.getMethod("addFirst",Object.class);var poll=m.getMethod("pollFirst");ArrayDeque<Integer> d=new ArrayDeque<>();
for(int i=0,n=r.nextInt(30);i<n;i++){int k=r.nextInt(3);if(k==0){add.invoke(c,i);d.addLast(i);}else if(k==1){addF.invoke(c,i);d.addFirst(i);}else{poll.invoke(c);d.pollFirst();}}
boolean desc=r.nextBoolean();Object it=desc?m.getMethod("descendingIterator").invoke(c):m.getMethod("iterator").invoke(c);Iterator<Integer> jt=desc?d.descendingIterator():d.iterator();
var I=Class.forName("org.teavm.classlib.java.util.TIterator");
try{while(jt.hasNext()){Object x=I.getMethod("next").invoke(it);Integer y=jt.next();if(!y.equals(x))throw new Error();if(r.nextInt(3)==0){I.getMethod("remove").invoke(it);jt.remove();}}
Object it2=m.getMethod("iterator").invoke(c);for(Integer y:d)if(!y.equals(I.getMethod("next").invoke(it2)))throw new Error();}catch(Throwable e){bad++;}}
System.out.println(bad+" of 20000 wrong");}}
