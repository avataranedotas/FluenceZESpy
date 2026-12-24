package pt.alexmol.fluencezespy;

import android.os.Looper;

import java.util.ArrayDeque;
import java.util.ArrayList;

/**
 * Created by alexandre.moleiro on 24-10-2015.
 *
 * Small event bus for the main thread. An event goes to the listeners registered at the time of
 * post(), in the order of their registration. An event posted by a listener is delivered after the
 * current one has reached all listeners. A listener gets nothing more once it is unregistered.
 */
class MyBus {

    interface Listener {
        void onBusEvent(Object event);
    }

    private static class Delivery {
        final Listener listener;
        final Object event;

        Delivery(Listener listener, Object event) {
            this.listener = listener;
            this.event = event;
        }
    }

    private static final MyBus BUS = new MyBus();

    private final ArrayList<Listener> listeners = new ArrayList<Listener>();
    private final ArrayDeque<Delivery> queue = new ArrayDeque<Delivery>();
    private boolean delivering = false;

    public static MyBus getInstance() {
        return BUS;
    }

    void register(Listener listener) {
        checkMainThread();
        if (listeners.contains(listener)) throw new IllegalArgumentException("Already registered: " + listener);
        listeners.add(listener);
    }

    void unregister(Listener listener) {
        checkMainThread();
        if (!listeners.remove(listener)) throw new IllegalArgumentException("Not registered: " + listener);
    }

    void post(Object event) {
        checkMainThread();
        for (Listener listener : listeners) queue.add(new Delivery(listener, event));

        //posted by a listener, the loop below is already running
        if (delivering) return;

        delivering = true;
        try {
            Delivery next;
            while ((next = queue.poll()) != null) {
                if (listeners.contains(next.listener)) next.listener.onBusEvent(next.event);
            }
        }
        finally {
            delivering = false;
        }
    }

    private static void checkMainThread() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new IllegalStateException("MyBus used outside of the main thread");
        }
    }

}
