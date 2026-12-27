package dev.joycon2.driver;

import java.util.Arrays;

public final class ReconnectChecks {
    public static void main(String[] args) {
        byte[] host = Protocol.address(" 20:01:02:03:04:ab ");
        assert Arrays.equals(host, new byte[]{32,1,2,3,4,(byte)171});
        for (String invalid : new String[]{null, "", "020000000000", "0:01:02:03:04:05",
                "00:00:00:00:00:00", "ff:FF:ff:ff:FF:ff", "02:00:00:00:00:00", "01:AA:00:xy:ff:02"}) {
            assert Protocol.address(invalid) == null;
        }
        byte[] wake = Arrays.copyOf(Protocol.prefix(1),16);
        assert !Protocol.targets(wake,host);
        for (int i=0;i<6;i++) wake[10+i]=host[5-i];
        assert Protocol.targets(wake,host);
        assert !Protocol.targets(wake,null);
        assert !Protocol.targets(Arrays.copyOf(wake,15),host);
        wake[11]++;
        assert !Protocol.targets(wake,host);
        System.out.println("OK: address format, Android placeholder, host identity and byte order");

        Reconnect state = new Reconnect();
        assert state.result() == Reconnect.Result.UNKNOWN;
        state.begin();
        state.observed(false);
        assert state.result() == Reconnect.Result.CONNECTING;
        state.lost();
        assert state.result() == Reconnect.Result.FAILED;
        state.observed(true);
        state.input();
        assert state.result() == Reconnect.Result.SYNC;
        state.begin();
        state.observed(false);
        state.input();
        state.lost();
        assert state.result() == Reconnect.Result.VERIFIED;
        state.begin();
        state.lost();
        assert state.result() == Reconnect.Result.WAITING;
        state.input();
        assert state.result() == Reconnect.Result.WAITING;
        state.otherHost();
        state.input();
        assert state.result() == Reconnect.Result.OTHER_HOST;
        state.observed(true);
        state.lost();
        assert state.result() == Reconnect.Result.FAILED;
        System.out.println("OK: remembered wake needs input, SYNC is distinct, disconnect and retry");
    }
}
