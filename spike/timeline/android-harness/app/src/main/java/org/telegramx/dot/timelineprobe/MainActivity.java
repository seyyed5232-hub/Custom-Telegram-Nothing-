package org.telegramx.dot.timelineprobe;

import android.app.Activity;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;

public final class MainActivity extends Activity {
  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    requestWindowFeature(Window.FEATURE_NO_TITLE);
    getWindow().setFlags(
        WindowManager.LayoutParams.FLAG_FULLSCREEN,
        WindowManager.LayoutParams.FLAG_FULLSCREEN
    );
    getWindow().setStatusBarColor(0xFF000000);
    getWindow().setNavigationBarColor(0xFF000000);
    setContentView(new TimelineGestureTestHost(this));
  }
}
