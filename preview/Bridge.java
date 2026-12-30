package app.presence;
class Bridge {
    static final boolean available=false, ready=false,busy=false;
    static boolean saved=false;
    static boolean recover(){return false;}
    static void visible(boolean shown){}
    static String retryNote(){return "";}
    static String avatarUrl(){return "";}
    static String note(){return "";}
    static void close(){}
    static String account="",connectionError="";
    static void connect(){}
    static void disconnect(){} 
    static void init(android.app.Activity activity){}
    static void clear(){}
    static void send(RpcProfile.Card card){}
}
