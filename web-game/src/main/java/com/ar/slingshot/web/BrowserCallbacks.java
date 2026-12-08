package com.ar.slingshot.web;

import org.teavm.jso.JSObject;

public interface BrowserCallbacks extends JSObject {
    void onPointer(String phase, double x, double y);

    void onRestart();

    void onStart3D();

    void onStartAR();

    void onBackToMenu();
}
