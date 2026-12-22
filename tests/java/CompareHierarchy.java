import java.nio.file.*;import java.util.*;import java.util.regex.*;
public class CompareHierarchy{public static void main(String[] a)throws Exception{Path r=Path.of(a[0]);int n=0;List<String> bad=new ArrayList<>();
Map<String,String> src=new HashMap<>();
for(Path p:(Iterable<Path>)Files.walk(r).filter(x->x.toString().endsWith(".java")).sorted()::iterator){String rel=r.relativize(p).toString();String[] q=rel.split("/");if(!List.of("java","javax").contains(q[0]))continue;
String s=q[q.length-1].replace(".java","");if(!s.startsWith("T"))continue;String nm=String.join(".",Arrays.copyOf(q,q.length-1))+"."+s.substring(1);
Class<?> c;try{c=Class.forName(nm,false,null);}catch(Throwable t){continue;}n++;String t=Files.readString(p).replaceAll("(?s)/\\*.*?\\*/","").replaceAll("//.*","");
Matcher m=Pattern.compile("(?:class|interface|enum|record)\\s+"+Pattern.quote(s)+"\\b([^{]*)\\{").matcher(t);if(!m.find()){bad.add("? "+nm);continue;}String h=m.group(1);
Class<?> sup=c.getSuperclass();if(sup!=null&&sup!=Object.class&&sup!=Enum.class&&sup!=Record.class){if(!Pattern.compile("extends\\s+[\\w.]*\\b(T?)"+sup.getSimpleName()+"\\b").matcher(h).find())bad.add(nm+" should extend "+sup.getName()+"   has:"+h.replaceAll("\\s+"," "));}
for(Class<?> i:c.getInterfaces()){if(List.of("Serializable","Cloneable","Constable","RandomAccess","ConstantDesc").contains(i.getSimpleName()))continue;if(!Pattern.compile("\\b(T?)"+i.getSimpleName()+"\\b").matcher(h).find())bad.add(nm+" should implement "+i.getName());}}
System.out.println(n+" stand-ins compared, "+bad.size()+" differ");bad.forEach(System.out::println);}}
