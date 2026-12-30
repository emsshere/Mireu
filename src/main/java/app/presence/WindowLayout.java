package app.presence;

// All thresholds use the current window in dp, including split-screen windows.
final class WindowLayout {
    final boolean grid,split;
    final int cap,rail,columns;
    WindowLayout(int width,int height,float fontScale){
        grid=width>=600;
        split=width>=840 && height>=480 && fontScale<=1.35f;
        cap=split?1260:grid?760:600;
        rail=split?116:0;
        int available=Math.min(width,cap)-rail-36;
        columns=grid?Math.min(5,Math.max(2,(available+12)/(fontScale>1.3f?218:178))):2;
    }
}
