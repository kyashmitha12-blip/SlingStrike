package com.ar.slingshot.web;

import org.teavm.jso.JSObject;

public interface AnimationFrameCallback extends JSObject {
    void onFrame(double timestamp);
}
