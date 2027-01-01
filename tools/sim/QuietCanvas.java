package com.flightframe;
import org.robolectric.annotation.*; import org.robolectric.shadows.*;
@Implements(android.graphics.Canvas.class) public class QuietCanvas extends ShadowLegacyCanvas { @Override public void appendDescription(String s) {} }
