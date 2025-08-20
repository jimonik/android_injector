package com.bytecat.algui.service;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
public class VpnPermissionActivity extends Activity {
    private static final int REQUEST_VPN = 0;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout ll = new LinearLayout(this);
        setContentView(ll);

        Button bt = new Button(this);
        bt.setText("请求权限");
        ll.addView(bt);
        bt.setOnClickListener(v -> requestVpnPermission());

        Button bt1 = new Button(this);
        bt1.setText("启动VPN");
        ll.addView(bt1);

        bt1.setOnClickListener(v -> startVpnService());

        ll.setGravity(Gravity.CENTER);
    }

    private void requestVpnPermission() {
        Intent intent = VpnService.prepare(this);
        if (intent != null) {
            startActivityForResult(intent, REQUEST_VPN);
        } else {
            startVpnService(); // 已授权，直接启动
        }
    }

    private void startVpnService() {
        Intent vpnIntent = new Intent(this, InjectVpnService.class);
        vpnIntent.putExtra("status", "start");
        startService(vpnIntent);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
    }
}
