package com.familytodo.spike;

import android.os.Bundle;

import com.familytodo.spike.bridge.FamilyTodoBridgePlugin;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        // The single custom bridge. Plugins must be registered before super.onCreate.
        registerPlugin(FamilyTodoBridgePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
