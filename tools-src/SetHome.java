import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class SetHome {
    public static void main(String[] args) throws Exception {
        Class<?> smCls = Class.forName("android.os.ServiceManager");
        Object binder = smCls.getMethod("getService", String.class).invoke(null, "package");
        Class<?> ibCls = Class.forName("android.os.IBinder");
        Class<?> stubCls = Class.forName("android.content.pm.IPackageManager$Stub");
        Object ipm = stubCls.getMethod("asInterface", ibCls).invoke(null, binder);

        Class<?> intentCls = Class.forName("android.content.Intent");
        Object home = intentCls.getConstructor().newInstance();
        intentCls.getMethod("setAction", String.class).invoke(home, "android.intent.action.MAIN");
        intentCls.getMethod("addCategory", String.class).invoke(home, "android.intent.category.HOME");
        intentCls.getMethod("addCategory", String.class).invoke(home, "android.intent.category.DEFAULT");

        Method qia = find(ipm.getClass(), "queryIntentActivities", 4);
        @SuppressWarnings("unchecked")
        List<Object> ris = (List<Object>) qia.invoke(ipm, home, null, 0, 0);
        Class<?> cnCls = Class.forName("android.content.ComponentName");
        List<Object> comps = new ArrayList<Object>();
        for (Object ri : ris) {
            Object ai = ri.getClass().getField("activityInfo").get(ri);
            String pkg = (String) ai.getClass().getField("packageName").get(ai);
            String name = (String) ai.getClass().getField("name").get(ai);
            comps.add(cnCls.getConstructor(String.class, String.class).newInstance(pkg, name));
        }
        System.out.println("resolve count=" + comps.size());
        for (Object c : comps)
            System.out.println("  " + cnCls.getMethod("flattenToShortString").invoke(c));

        Object set = java.lang.reflect.Array.newInstance(cnCls, comps.size());
        for (int i = 0; i < comps.size(); i++) java.lang.reflect.Array.set(set, i, comps.get(i));

        Class<?> ifCls = Class.forName("android.content.IntentFilter");
        Object filter = ifCls.getConstructor().newInstance();
        ifCls.getMethod("addAction", String.class).invoke(filter, "android.intent.action.MAIN");
        ifCls.getMethod("addCategory", String.class).invoke(filter, "android.intent.category.HOME");
        ifCls.getMethod("addCategory", String.class).invoke(filter, "android.intent.category.DEFAULT");

        Object cats = intentCls.getMethod("getCategories").invoke(home);
        Class<?> uriCls = Class.forName("android.net.Uri");
        int match = (Integer) ifCls.getMethod("match",
                String.class, String.class, String.class, uriCls, Set.class, String.class)
                .invoke(filter, "android.intent.action.MAIN", null, null, null, cats, "SetHome");

        Object pref = cnCls.getConstructor(String.class, String.class)
                .newInstance("dev.lavastick", "dev.lavastick.HomeActivity");

        Method apa = find(ipm.getClass(), "addPreferredActivity", 5);
        apa.invoke(ipm, filter, match, set, pref, 0);
        System.out.println("DONE match=0x" + Integer.toHexString(match));
    }

    static Method find(Class<?> c, String n, int params) {
        for (Class<?> k = c; k != null; k = k.getSuperclass())
            for (Method m : k.getMethods())
                if (m.getName().equals(n) && m.getParameterTypes().length == params) {
                    m.setAccessible(true);
                    return m;
                }
        throw new RuntimeException("no method " + n + "/" + params);
    }
}
