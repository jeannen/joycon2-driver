package dev.joycon2.driver;

// A wake burst contains many advertisements. Retry after a quiet gap or a bounded interval.
final class Wake {
    static boolean allowed(String saved, String peer, boolean sync, boolean setupVisible) {
        if (!saved.isEmpty()) return saved.equals(peer);
        return setupVisible && sync;
    }

    private long lastSeen=-1,lastAttempt=-1;
    boolean accept(boolean sync,boolean known,long now){
        if(sync) return true;
        if(!known) return false;
        boolean fresh=lastSeen<0 || now-lastSeen>=1800;
        lastSeen=now;
        if(!fresh && now-lastAttempt<5000) return false;
        lastAttempt=now;
        return true;
    }
}
