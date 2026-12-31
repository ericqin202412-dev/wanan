import javassist.*; import javassist.bytecode.*; import java.util.*; import java.util.jar.*;
/** 把只有空壳的 android.jar 变成可以调用的模拟版 */
public class MockJar {
  static ClassPool P=new ClassPool(true);
  static void body(String c,String m,String b,String... ps) throws Exception{
    CtClass k=P.get(c); CtClass[] a=new CtClass[ps.length]; for(int i=0;i<a.length;i++)a[i]=P.get(ps[i]);
    k.getDeclaredMethod(m,a).setBody("{"+b+"}");}
  public static void main(String[] a) throws Exception{
    P.insertClassPath(a[0]); P.insertClassPath(a[1]);
    List<String> names=new ArrayList<>();
    try(JarFile j=new JarFile(a[0])){ for(JarEntry e:Collections.list(j.entries())) if(e.getName().startsWith("android/")&&e.getName().endsWith(".class")) names.add(e.getName().replace('/','.').replaceAll("\\.class$",""));}
    for(String n:names){ CtClass c=P.get(n);
      for(CtBehavior b:c.getDeclaredBehaviors()){ b.getMethodInfo().removeAttribute("MethodParameters"); if(Modifier.isAbstract(b.getModifiers()))continue; if(Modifier.isNative(b.getModifiers()))b.setModifiers(b.getModifiers()&~Modifier.NATIVE);
        if(b instanceof CtMethod){ CtMethod m=(CtMethod)b; boolean self=!Modifier.isStatic(m.getModifiers())&&m.getMethodInfo().getDescriptor().endsWith(")L"+n.replace('.','/')+";"); try{m.setBody(self?"return this;":null);}catch(CannotCompileException ex){} }
        else if(b instanceof CtConstructor && !((CtConstructor)b).isClassInitializer()){ CodeAttribute ca=b.getMethodInfo().getCodeAttribute(); CodeIterator it=ca.iterator();
          while(it.hasNext()){int p=it.next(); if(it.byteAt(p)==Opcode.NEW){ int idx=it.u16bitAt(p+1); if(b.getMethodInfo().getConstPool().getClassInfo(idx).equals("java.lang.RuntimeException")){it.writeByte(Opcode.RETURN,p);for(int q=p+1;q<it.getCodeLength();q++)it.writeByte(Opcode.NOP,q);it.writeByte(Opcode.RETURN,it.getCodeLength()-1);break;}}}}}}
    String S="java.lang.String",CS="java.lang.CharSequence",H="app.zaowan.guard.Sim.",PT="android.graphics.Paint",PH="android.graphics.Path";
    body("android.content.ContextWrapper","getSharedPreferences","return "+H+"PREFS;",S,"int");
    for(String c:new String[]{"android.content.ContextWrapper","android.view.ContextThemeWrapper"}){
      body(c,"getResources","return "+H+"res();");}
    body("android.content.ContextWrapper","getPackageName","return \"app.zaowan.guard\";");
    body("android.content.ContextWrapper","getSystemService","return "+H+"sys($1);",S);
    body("android.accessibilityservice.AccessibilityService","getSystemService","return "+H+"sys($1);",S);
    body("android.widget.Toast","makeText","return new android.widget.Toast($1);","android.content.Context",CS,"int");
    body("android.app.Activity","getSystemService","return "+H+"sys($1);",S);
    body("android.view.ContextThemeWrapper","getSystemService","return "+H+"sys($1);",S);
    body("android.content.Context","getColor","return "+H+"color($1);","int");
    body("android.content.res.Resources","getDisplayMetrics","return "+H+"DM;");
    body("android.provider.Settings$Secure","getString","return "+H+"secure($2);","android.content.ContentResolver",S);
    body("android.widget.TextView","setText",H+"text($0,$1);",CS);
    body("android.view.View","setOnClickListener",H+"click($0,$1);","android.view.View$OnClickListener");
    body("android.view.ViewGroup","removeAllViews",H+"clear();");
    body("android.accessibilityservice.AccessibilityService","performGlobalAction",H+"act($1);return true;","int");
    body("android.media.AudioManager","getMode","return 0;"); body("android.os.PowerManager","isInteractive","return true;");
    body("android.view.View","getWidth","return 1000;");
    for(String m:new String[]{"setColor"}) body(PT,m,H+"color=$1;","int");
    body(PT,"setTextSize",H+"size=$1;","float"); body(PT,"setStrokeWidth",H+"stroke=$1;","float");
    body(PT,"setStyle",H+"fill=$1==android.graphics.Paint$Style.FILL;","android.graphics.Paint$Style");
    body(PH,"addCircle",H+"circle($0,$1,$2,$3);","float","float","float","android.graphics.Path$Direction");
    body(PH,"op",H+"op($0,$1);return true;",PH,"android.graphics.Path$Op");
    body(PH,"moveTo",H+"to($0,$1,$2,true);","float","float"); body(PH,"lineTo",H+"to($0,$1,$2,false);","float","float");
    body("android.graphics.Canvas","drawPath",H+"draw($1);",PH,PT);
    body("android.graphics.Canvas","drawText",H+"str($1,$2,$3);",S,"float","float",PT);
    body("android.graphics.Canvas","drawLine",H+"line($1,$2,$3,$4);","float","float","float","float",PT);
    // 编译用的 API 23 里没有、程序用反射调用的部分
    CtClass nc=P.makeClass("android.app.NotificationChannel"); nc.addConstructor(CtNewConstructor.make("public NotificationChannel(String a,CharSequence b,int c){}",nc)); names.add(nc.getName());
    CtClass nm=P.get("android.app.NotificationManager"); nm.addMethod(CtNewMethod.make("public void createNotificationChannel(android.app.NotificationChannel c){}",nm)); nm.addMethod(CtNewMethod.make("public boolean areNotificationsEnabled(){return "+H+"notify;}",nm));
    CtClass nb=P.get("android.app.Notification$Builder"); nb.addConstructor(CtNewConstructor.make("public Builder(android.content.Context c,String s){}",nb));
    nb.getDeclaredMethod("build").setBody("return new android.app.Notification();");
    body("android.app.NotificationManager","notify",H+"note(\"notify\"+$1);","int","android.app.Notification"); body("android.app.NotificationManager","cancel",H+"note(\"cancel\"+$1);","int");
    body("android.app.Service","startForeground",H+"note(\"foreground\"+$1);","int","android.app.Notification");
    body("android.app.AlarmManager","set",H+"note(\"alarm\");","int","long","android.app.PendingIntent");
    body("android.os.PowerManager","isIgnoringBatteryOptimizations","return "+H+"notify;",S);
    body("android.content.ContextWrapper","checkSelfPermission","return "+H+"secure?0:-1;",S); body("android.content.ContextWrapper","getApplicationContext","return this;");
    body("android.provider.Settings$Secure","putString","return "+H+"put($3);","android.content.ContentResolver",S,S);
    body("android.os.Handler","postDelayed","return "+H+"later($1);","java.lang.Runnable","long");
    CtClass xi=P.makeClass("android.app.ApplicationExitInfo"); xi.addConstructor(CtNewConstructor.defaultConstructor(xi)); xi.addMethod(CtNewMethod.make("public long getTimestamp(){return 1000L;}",xi)); xi.addMethod(CtNewMethod.make("public int getReason(){return 10;}",xi)); xi.addMethod(CtNewMethod.make("public String getDescription(){return \"remove task\";}",xi)); names.add(xi.getName());
    CtClass am=P.get("android.app.ActivityManager"); am.addMethod(CtNewMethod.make("public java.util.List getHistoricalProcessExitReasons(String a,int b,int c){return java.util.Collections.singletonList(new android.app.ApplicationExitInfo());}",am));
    CtClass at=P.get("android.app.ActivityManager$AppTask"); at.getDeclaredConstructors()[0].setModifiers(Modifier.PUBLIC);
    am.getDeclaredMethod("getAppTasks").setBody("return java.util.Collections.singletonList(new android.app.ActivityManager$AppTask());");
    body("android.app.ActivityManager$AppTask","setExcludeFromRecents",H+"note(\"hide\"+$1);","boolean");
    body("android.content.BroadcastReceiver","goAsync","return (android.content.BroadcastReceiver$PendingResult)"+H+"pending();");
    body("android.content.Intent","getAction","return "+H+"action;");
    for(String n:names) P.get(n).writeFile(a[2]);
  }}
