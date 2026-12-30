package app.presence;
class WindowChecks {
    public static void main(String[] args){
        for(int[] size:new int[][]{{360,800},{412,915},{540,700},{600,960},{768,1024},{800,1280},{840,600},{960,600},{1024,768},{1280,800},{1600,1000},{915,412}}){
            for(float scale:new float[]{1,1.5f}){
                WindowLayout w=new WindowLayout(size[0],size[1],scale);
                int content=Math.min(w.cap,size[0])-w.rail-36;
                int tile=(content-12*(w.columns-1))/w.columns;
                if(w.grid)assert tile>=165 && tile<=330;
                if(w.split)assert (content-18)/2>=330;
                if(size[0]<600 || size[1]<480 || scale>1.35f)assert !w.split;
                if(scale==1)System.out.println(size[0]+"x"+size[1]+"  columns="+w.columns+" split="+w.split+" tile="+tile);
            }
        }
    }
}
