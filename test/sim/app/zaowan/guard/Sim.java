package app.zaowan.guard;
import android.content.SharedPreferences; import android.view.*; import android.view.accessibility.AccessibilityEvent; import java.util.*; import java.lang.reflect.*; import java.awt.*; import java.awt.geom.*; import java.awt.image.BufferedImage;
public class Sim {
  public static final Map<String,Object> M=new HashMap<>();
  public static final SharedPreferences PREFS=(SharedPreferences)Proxy.newProxyInstance(Sim.class.getClassLoader(),new Class[]{SharedPreferences.class},(p,m,a)->{
    String n=m.getName(); if(n.equals("getAll"))return new HashMap<>(M);
    if(n.startsWith("get"))return M.containsKey(a[0])?M.get(a[0]):a[1];
    if(n.equals("edit")){ Object[] self=new Object[1]; Map<String,Object> w=new LinkedHashMap<>(); return self[0]=Proxy.newProxyInstance(Sim.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(q,k,b)->{ String o=k.getName(); if(o.equals("apply")||o.equals("commit")){w.forEach((x,y)->{if(y==null)M.remove(x);else M.put(x,y);});return o.equals("commit")?true:null;} w.put((String)b[0],o.equals("remove")?null:b[1]); return q;}); }
    return null;});
  public static final android.util.DisplayMetrics DM=new android.util.DisplayMetrics();
  public static Object res(){ try{ return U.allocateInstance(android.content.res.Resources.class);}catch(Exception e){throw new RuntimeException(e);} }
  static sun.misc.Unsafe U; static{ try{ Field f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); U=(sun.misc.Unsafe)f.get(null);}catch(Exception e){throw new RuntimeException(e);} DM.density=3; }
  public static Object sys(String n){ try{ switch(n){ case "power":return U.allocateInstance(android.os.PowerManager.class); case "keyguard":return U.allocateInstance(android.app.KeyguardManager.class); case "activity":return U.allocateInstance(android.app.ActivityManager.class); case "notification":return U.allocateInstance(android.app.NotificationManager.class); case "alarm":return U.allocateInstance(android.app.AlarmManager.class); case "audio":return U.allocateInstance(android.media.AudioManager.class); case "window":return Proxy.newProxyInstance(Sim.class.getClassLoader(),new Class[]{android.view.WindowManager.class},(p,m,a)->{if(m.getName().equals("addView"))shown++;return null;}); } }catch(Exception e){throw new RuntimeException(e);} return null; }
  static int shown; static boolean enabled=true;
  public static boolean notify=true,secure; public static String action; static String list; static java.util.List<String> notes=new ArrayList<>(),puts=new ArrayList<>(); static java.util.List<Runnable> q=new ArrayList<>(); static boolean hold;
  public static void note(String s){notes.add(s);} public static boolean put(String v){puts.add(v);list=v;return true;} public static boolean later(Runnable r){if(hold)q.add(r);return true;}
  public static Object pending(){ try{ return U.allocateInstance(android.content.BroadcastReceiver.PendingResult.class);}catch(Exception e){throw new RuntimeException(e);} }
  static void runAll(){ for(int i=0;i<9&&!q.isEmpty();i++){ java.util.List<Runnable> x=new ArrayList<>(q); q.clear(); for(Runnable r:x)r.run(); } }
  public static String secure(String k){ return k.equals("enabled_accessibility_services")&&enabled?(list!=null?list:"com.other/.S:app.zaowan.guard/app.zaowan.guard.GuardService"):null; }
  static final Map<Object,String> T=new LinkedHashMap<>(); static final Map<Object,View.OnClickListener> C=new IdentityHashMap<>();
  public static void text(Object v,CharSequence s){ T.put(v,""+s);} public static void click(Object v,View.OnClickListener l){ C.put(v,l);} 
  public static void clear(){T.clear();C.clear();}
  static java.util.List<Integer> acts=new ArrayList<>(); public static void act(int i){acts.add(i);}
  static void press(String s){ for(Object o:new ArrayList<>(T.keySet())) if(T.get(o).startsWith(s)&&C.get(o)!=null){C.get(o).onClick((View)o);return;} throw new AssertionError("no button "+s+" in "+T.values()); }
  static void ok(boolean b,String m){ if(!b)throw new AssertionError(m); System.out.println("ok  "+m); }
  static void screen(String n){ System.out.println("--- "+n+": "+String.join(" | ",T.values()).replace("\n","/")); }
  // drawing
  public static int color; public static float size,stroke; public static boolean fill=true; static Graphics2D G; static Map<Object,Area> A=new IdentityHashMap<>(); static Map<Object,GeneralPath> L=new IdentityHashMap<>();
  public static int color(int id){ return id==R.color.sub?0xFF5D6375:id==R.color.accent?0xFF3D4FB8:0xFF1B1E2B; }
  public static void circle(Object p,float x,float y,float r){A.put(p,new Area(new Ellipse2D.Float(x-r,y-r,2*r,2*r)));}
  public static void op(Object p,Object q){A.get(p).subtract(A.get(q));}
  public static void to(Object p,float x,float y,boolean mv){ if(mv){GeneralPath g=new GeneralPath();g.moveTo(x,y);L.put(p,g);}else L.get(p).lineTo(x,y);}
  public static void draw(Object p){ Shape s=A.containsKey(p)?A.get(p):L.get(p); G.setColor(new Color(color)); G.setStroke(new BasicStroke(stroke)); if(fill)G.fill(s);else G.draw(s);}
  public static void str(String s,float x,float y){ G.setColor(new Color(color)); G.setFont(new Font("Noto Sans CJK SC",0,(int)size)); G.drawString(s,x-G.getFontMetrics().stringWidth(s)/2f,y);}
  public static void line(float a,float b,float c,float d){ G.setColor(new Color(color)); G.setStroke(new BasicStroke(stroke)); G.draw(new Line2D.Float(a,b,c,d)); }

  static String pk,cl; 
  static void recv() throws Exception { android.content.Context c=new MainActivity(); new WatchReceiver().onReceive(c,new android.content.Intent()); runAll(); }
  static void ev(GuardService g,Object[] st,int type) throws Exception{}
  public static void main(String[] x) throws Exception{
    long now=System.currentTimeMillis(), L0=Store.local(now); int today=Days.day(L0), min=Days.minute(L0);
    // 首次安装：固定时段刚结束、现在不拦截
    int s0=Rules.mod(min-300,1440), e0=Rules.mod(min-10,1440);
    M.put("start",s0); M.put("end",e0);
    GuardService g=new GuardService(); g.onServiceConnected();
    Store st=new Store(g); ok(st.total()==0,"first run records nothing for a window already over");
    // 升级后跑了 6 天，中间第 2 天关掉过守护
    M.put("since",now-7*86400000L); M.put("settled",today-7);
    g=new GuardService(); g.onServiceConnected(); ok(st.total()==7,"7 finished windows kept: "+st.total());
    int last=st.total(); M.put("off",now-120*60000L); M.put("settled",today-1); M.remove("d"+today); M.remove("d"+(today+1));
    g=new GuardService(); g.onServiceConnected();
    boolean b=st.mark(today)==Days.BROKEN||st.mark(today+1)==Days.BROKEN||st.mark(today-1)==Days.BROKEN; ok(b,"turned off inside window is recorded as broken");
    int bd=st.canMakeUp(); ok(bd!=Days.NO_DAY,"make-up available"); int before=st.total(); st.makeUp(bd); ok(st.total()==before+1&&st.canMakeUp()==Days.NO_DAY,"make-up once a week");
    // 固定时段进行中 + 抖音
    M.put("start",Rules.mod(min-30,1440)); M.put("end",Rules.mod(min+30,1440)); 
    ok(st.inFixed()&&st.blockingNow(),"blocking"); 
    Field tf=GuardService.class.getDeclaredField("tracker"); tf.setAccessible(true); Tracker tr=(Tracker)tf.get(g);
    Method ch=GuardService.class.getDeclaredMethod("check"); ch.setAccessible(true); Field lb=GuardService.class.getDeclaredField("lastBlock"); lb.setAccessible(true);
    lb.set(g,-60000L); tr.onWindow("com.ss.android.ugc.aweme","x"); clear(); ch.invoke(g); ok(acts.contains(2)&&shown>0,"douyin -> HOME and cover"); screen("拦截页");
    acts.clear(); lb.set(g,-60000L); tr.onWindow("com.tencent.mm","com.tencent.mm.plugin.finder.ui.FinderHomeUI"); ch.invoke(g); ok(acts.equals(java.util.Arrays.asList(1)),"finder -> BACK");
    // 界面
    MainActivity a=new MainActivity(); a.onCreate(null);
    Method build=MainActivity.class.getDeclaredMethod("build"); build.setAccessible(true); build.invoke(a); screen("今天");
    press("申请放行"); ok(Rules.waiting(System.currentTimeMillis(),st.releaseAt()),"release waits"); screen("等待放行");
    M.put("release",System.currentTimeMillis()-11*60000L); ok(!st.blockingNow(),"open after 10 min"); int fd=Days.fixedDay(L0,st.start(),st.end()); M.remove("d"+fd); st.noteRelease(); ok(st.mark(fd)==Days.RELEASED,"release marks grey moon");
    M.put("release",System.currentTimeMillis()-26*60000L); ok(st.blockingNow(),"blocks again after 15 min"); M.put("release",0L);
    M.put("hon0",false); M.put("htime1",Rules.mod(min+5,1440)); build.invoke(a); press("打卡"); int cd=Days.checkInDay(L0,st.habitTime(1)); ok(st.checked(cd,1),"check-in saved"); 
    M.put("hon0",true); M.put("htime0",Rules.mod(min+5,1440)); clear(); Method re=GuardService.class.getDeclaredMethod("remind"); re.setAccessible(true); Field cv=GuardService.class.getDeclaredField("cover"); cv.setAccessible(true); 
    for(int i=0;i<3;i++){cv.set(g,null);clear();re.invoke(g);screen("提醒"+i);} 
    build.invoke(a); press("日历"); screen("日历"); press("上个月"); press("设置"); screen("设置"); press("开始");
    M.put("start",0);M.put("end",0); build.invoke(a); M.put("periods","840,960,31;"); build.invoke(a); press("今天"); screen("无固定时段");
    enabled=false; build.invoke(a); screen("未开启");
    // 防止被系统关掉
    enabled=true; notes.clear(); g=new GuardService(); g.onServiceConnected(); ok(notes.contains("foreground1")&&notes.contains("alarm")&&notes.contains("cancel2"),"service goes foreground: "+notes);
    notify=false; M.remove("vendor"); a=new MainActivity(); a.onCreate(null); build.invoke(a); screen("还没设好"); press("允许自启动"); M.put("vendor",true); press("锁定后台"); press("允许后台运行"); press("允许显示通知");
    notify=true; build.invoke(a); ok(T.values().contains("锁定后台"),"lock step still asked"); M.put("lock",true); GuardService.running=false; clear(); build.invoke(a); screen("被停掉"); ok(!T.values().toString().contains("让它不容易被关掉"),"setup card hides when done");
    press("设置"); screen("设置里的状态"); press("运行记录"); KeepAlive.catchCrash(a); KeepAlive.catchCrash(a); Thread.UncaughtExceptionHandler uh=Thread.getDefaultUncaughtExceptionHandler(); uh.uncaughtException(Thread.currentThread(),new IllegalStateException("x")); ok(st.crash().contains("IllegalStateException: x"),"crash is saved"); Thread.setDefaultUncaughtExceptionHandler(null); System.out.println(KeepAlive.exits(a)); ok(KeepAlive.exits(a).contains("被划掉或强行停止 · remove task"),"exit reason shown"); KeepAlive.hide(a,true); ok(notes.contains("hidetrue"),"hidden from recents"); press("今天");
    hold=true; q.clear();
    action=KeepAlive.CHECK; notes.clear(); puts.clear(); recv(); ok(notes.contains("notify2")&&puts.isEmpty(),"stopped without permission -> reminder "+notes);
    secure=true; notes.clear(); recv(); ok(puts.equals(java.util.Arrays.asList("com.other/.S","com.other/.S:app.zaowan.guard/app.zaowan.guard.GuardService")),"stopped with permission -> toggled, others kept "+puts);
    clear(); build.invoke(a); screen("可自动恢复");
    enabled=false; notes.clear(); puts.clear(); recv(); ok(puts.isEmpty()&&!notes.contains("notify2"),"switched off by user -> left alone");
    enabled=true; GuardService.running=true; notes.clear(); recv(); ok(puts.isEmpty()&&!notes.contains("notify2"),"running -> nothing to do"); hold=false; secure=false;
    // 画出月历
    M.keySet().removeIf(k->k.matches("[dc]\\d+")); int first=today-Calendar.getInstance().get(Calendar.DAY_OF_MONTH)+1; int[] mk={1,1,1,3,1,1,2,1,4,1,1,1,1,1,1,2,1,1,3,1,1,1,1,1,1,1,1};
    for(int i=0;i<mk.length;i++){M.put("d"+(first+i),mk[i]);M.put("c"+(first+i),i%5==0?1:i%3==0?7:3);} 
    MonthView v=new MonthView(a); v.show(st,first,31,today); BufferedImage im=new BufferedImage(1000,3*(28+62*6),1); G=im.createGraphics(); G.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); G.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON); G.setColor(Color.WHITE); G.fillRect(0,0,1000,2000); v.onDraw(new android.graphics.Canvas()); javax.imageio.ImageIO.write(im,"png",new java.io.File("../../out/sim/calendar.png"));
    System.out.println("ALL OK"); }
}
