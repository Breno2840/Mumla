/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package se.lublin.mumla.service;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import se.lublin.humla.model.IChannel;
import se.lublin.humla.model.IUser;
import se.lublin.humla.model.TalkState;
import se.lublin.humla.util.HumlaObserver;
import se.lublin.mumla.R;
import se.lublin.mumla.Settings;
import se.lublin.mumla.channel.ChannelAdapter;

/** Floating channel overlay with expanded and compact modes. */
public class MumlaOverlay {
    private static final String TAG = MumlaOverlay.class.getName();
    public static final int DEFAULT_WIDTH = 200;
    public static final int DEFAULT_HEIGHT = 240;
    private static final int BUBBLE_SIZE_DP = 64;
    private static final int BUBBLE_WINDOW_PADDING_DP = 16;
    private static final long HOLD_DELAY_MS = 350L;

    private final MumlaService mService;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final int mTouchSlop;
    private final HumlaObserver mObserver = new HumlaObserver() {
        @Override public void onUserTalkStateUpdated(IUser user) {
            if (mChannelAdapter != null) mChannelAdapter.notifyDataSetChanged();
            try {
                if (user != null && user.getSession() == mService.getSessionId()) {
                    setSelfTalking(user.getTalkState() == TalkState.TALKING);
                }
            } catch (IllegalStateException e) {
                Log.d(TAG, "Unable to read local talk state", e);
            }
        }
        @Override public void onUserStateUpdated(IUser user) {
            if (mChannelAdapter != null && user.getChannel() != null &&
                    user.getChannel().equals(mService.getSessionChannel()))
                mChannelAdapter.notifyDataSetChanged();
        }
        @Override public void onUserJoinedChannel(IUser user, IChannel newChannel, IChannel oldChannel) {
            int selfSession;
            try { selfSession = mService.getSessionId(); }
            catch (IllegalStateException e) { Log.d(TAG, "onUserJoinedChannel", e); return; }
            if (user.getSession() == selfSession) {
                mChannelAdapter.setChannel(mService.getSessionChannel());
            } else if (newChannel.getId() == mService.getSessionChannel().getId() ||
                    oldChannel.getId() == mService.getSessionChannel().getId()) {
                mChannelAdapter.notifyDataSetChanged();
            }
        }
    };

    private View mOverlayView;
    private View mBubbleView;
    private TextView mBubbleLetter;
    private ValueAnimator mBubblePulseAnimator;
    private boolean mSelfTalking;
    private ListView mOverlayList;
    private ChannelAdapter mChannelAdapter;
    private ImageView mTalkButton;
    private ImageView mCloseButton;
    private View mMinimizeButton;
    private ImageView mDragButton;
    private View mTitleView;
    private WindowManager.LayoutParams mOverlayParams;
    private boolean mShown;
    private boolean mMinimized;
    private boolean mBubbleLongPress;
    private boolean mBubblePttStarted;
    private float mBubbleDownX, mBubbleDownY;
    private int mExpandedWidth, mExpandedHeight;

    public MumlaOverlay(MumlaService service) {
        mService = service;
        mTouchSlop = ViewConfiguration.get(service).getScaledTouchSlop();
        mOverlayView = View.inflate(service, R.layout.overlay, null);
        mBubbleView = View.inflate(service, R.layout.overlay_bubble, null);
        mBubbleLetter = (TextView) mBubbleView.findViewById(R.id.overlay_bubble_letter);
        mTalkButton = (ImageView) mOverlayView.findViewById(R.id.overlay_talk);
        mDragButton = (ImageView) mOverlayView.findViewById(R.id.overlay_drag);
        mCloseButton = (ImageView) mOverlayView.findViewById(R.id.overlay_close);
        mMinimizeButton = mOverlayView.findViewById(R.id.overlay_minimize);
        mTitleView = mOverlayView.findViewById(R.id.overlay_title);
        mOverlayList = (ListView) mOverlayView.findViewById(R.id.overlay_list);

        final WindowManager wm = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
        mTitleView.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = e.getRawX() - mOverlayParams.x;
                    startY = e.getRawY() - mOverlayParams.y;
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    mOverlayParams.x = (int) (e.getRawX() - startX);
                    mOverlayParams.y = (int) (e.getRawY() - startY);
                    wm.updateViewLayout(mOverlayView, mOverlayParams);
                    return true;
                }
                return e.getAction() == MotionEvent.ACTION_UP;
            }
        });

        mDragButton.setOnTouchListener(new View.OnTouchListener() {
            private float x, y, width, height;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    x = e.getRawX(); y = e.getRawY();
                    width = mOverlayView.getWidth(); height = mOverlayView.getHeight();
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    mOverlayParams.width = Math.max(dp(160), (int) (width + e.getRawX() - x));
                    mOverlayParams.height = Math.max(dp(120), (int) (height + e.getRawY() - y));
                    mExpandedWidth = mOverlayParams.width;
                    mExpandedHeight = mOverlayParams.height;
                    wm.updateViewLayout(mOverlayView, mOverlayParams);
                    return true;
                }
                return e.getAction() == MotionEvent.ACTION_UP ||
                        e.getAction() == MotionEvent.ACTION_CANCEL;
            }
        });

        mTalkButton.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    mService.onTalkKeyDown();
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_UP ||
                        e.getAction() == MotionEvent.ACTION_CANCEL) {
                    mService.onTalkKeyUp();
                    return true;
                }
                return true;
            }
        });

        mMinimizeButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { minimize(); }
        });
        mCloseButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hide(); }
        });
        configureBubbleTouch(wm);

        DisplayMetrics metrics = service.getResources().getDisplayMetrics();
        mExpandedWidth = (int) (DEFAULT_WIDTH * metrics.density);
        mExpandedHeight = (int) (DEFAULT_HEIGHT * metrics.density);
        mOverlayParams = new WindowManager.LayoutParams(mExpandedWidth, mExpandedHeight,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        mOverlayParams.gravity = Gravity.TOP | Gravity.LEFT;
        mOverlayParams.windowAnimations = android.R.style.Animation_Dialog;
        setPushToTalkShown(isPttEnabled());
    }

    private void configureBubbleTouch(final WindowManager wm) {
        final Runnable hold = new Runnable() {
            @Override public void run() {
                if (!mShown || !mMinimized || !isPttEnabled()) return;
                mBubbleLongPress = true;
                mService.onTalkKeyDown();
                mBubblePttStarted = true;
            }
        };
        mBubbleView.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        mBubbleDownX = e.getRawX();
                        mBubbleDownY = e.getRawY();
                        mBubbleLongPress = false;
                        mBubblePttStarted = false;
                        if (isPttEnabled()) mHandler.postDelayed(hold, HOLD_DELAY_MS);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - mBubbleDownX;
                        float dy = e.getRawY() - mBubbleDownY;
                        if (Math.abs(dx) > mTouchSlop || Math.abs(dy) > mTouchSlop) {
                            mHandler.removeCallbacks(hold);
                            if (!mBubbleLongPress) {
                                mOverlayParams.x += (int) dx;
                                mOverlayParams.y += (int) dy;
                                mBubbleDownX = e.getRawX();
                                mBubbleDownY = e.getRawY();
                                wm.updateViewLayout(mBubbleView, mOverlayParams);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        mHandler.removeCallbacks(hold);
                        if (mBubblePttStarted) {
                            mService.onTalkKeyUp();
                        } else if (!mBubbleLongPress && e.getAction() == MotionEvent.ACTION_UP) {
                            expand();
                        }
                        mBubblePttStarted = false;
                        return true;
                }
                return true;
            }
        });
    }

    private boolean isPttEnabled() {
        return Settings.ARRAY_INPUT_METHOD_PTT.equals(Settings.getInstance(mService).getInputMethod());
    }

    private int dp(int value) {
        return (int) (value * mService.getResources().getDisplayMetrics().density);
    }

    public boolean isShown() { return mShown; }

    public void show() {
        if (mShown) return;
        mShown = true;
        mMinimized = false;
        mChannelAdapter = new ChannelAdapter(mService, mService.getSessionChannel());
        mOverlayList.setAdapter(mChannelAdapter);
        mService.registerObserver(mObserver);
        WindowManager wm = (WindowManager) mService.getSystemService(Context.WINDOW_SERVICE);
        wm.addView(mOverlayView, mOverlayParams);
    }

    public void minimize() {
        if (!mShown || mMinimized) return;
        WindowManager wm = (WindowManager) mService.getSystemService(Context.WINDOW_SERVICE);
        try {
            wm.removeView(mOverlayView);
            mMinimized = true;
            updateBubblePulse();
            mOverlayParams.width = dp(BUBBLE_SIZE_DP + BUBBLE_WINDOW_PADDING_DP);
            mOverlayParams.height = dp(BUBBLE_SIZE_DP + BUBBLE_WINDOW_PADDING_DP);
            wm.addView(mBubbleView, mOverlayParams);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "Unable to minimize overlay", e);
        }
    }

    public void expand() {
        if (!mShown || !mMinimized) return;
        WindowManager wm = (WindowManager) mService.getSystemService(Context.WINDOW_SERVICE);
        try {
            wm.removeView(mBubbleView);
            mMinimized = false;
            mOverlayParams.width = mExpandedWidth;
            mOverlayParams.height = mExpandedHeight;
            wm.addView(mOverlayView, mOverlayParams);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "Unable to expand overlay", e);
        }
    }

    public void hide() {
        if (!mShown) return;
        mShown = false;
        mHandler.removeCallbacksAndMessages(null);
        mService.unregisterObserver(mObserver);
        mOverlayList.setAdapter(null);
        try {
            WindowManager wm = (WindowManager) mService.getSystemService(Context.WINDOW_SERVICE);
            wm.removeView(mMinimized ? mBubbleView : mOverlayView);
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "Overlay already removed", e);
        }
        mMinimized = false;
    }

    private void setSelfTalking(boolean talking) {
        mSelfTalking = talking;
        updateBubblePulse();
    }

    private void updateBubblePulse() {
        if (mMinimized && mShown && mSelfTalking) {
            if (mBubblePulseAnimator == null || !mBubblePulseAnimator.isStarted()) {
                mBubblePulseAnimator = ValueAnimator.ofFloat(0f, 1f);
                mBubblePulseAnimator.setDuration(620L);
                mBubblePulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
                mBubblePulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
                mBubblePulseAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
                mBubblePulseAnimator.addUpdateListener(animation -> {
                    float pulse = (Float) animation.getAnimatedValue();
                    float scale = 1f + (0.10f * pulse);
                    mBubbleLetter.setScaleX(scale);
                    mBubbleLetter.setScaleY(scale);
                    mBubbleLetter.setAlpha(0.88f + (0.12f * pulse));
                });
                mBubblePulseAnimator.start();
            }
        } else {
            stopBubblePulse();
        }
    }

    private void stopBubblePulse() {
        if (mBubblePulseAnimator != null) {
            mBubblePulseAnimator.cancel();
            mBubblePulseAnimator = null;
        }
        if (mBubbleView != null) {
            mBubbleLetter.setScaleX(1f);
            mBubbleLetter.setScaleY(1f);
            mBubbleLetter.setAlpha(1f);
        }
    }

    public void setPushToTalkShown(boolean showPtt) {
        mTalkButton.setVisibility(showPtt ? View.VISIBLE : View.GONE);
    }
}
