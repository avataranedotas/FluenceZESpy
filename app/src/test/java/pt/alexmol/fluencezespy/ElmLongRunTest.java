package pt.alexmol.fluencezespy;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import pt.alexmol.fluencezespy.ElmProtocolTest.CarWithoutFrames;
import pt.alexmol.fluencezespy.ElmProtocolTest.TestElm;
import pt.alexmol.fluencezespy.ElmProtocolTest.TestTask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Long connections: the app in the background, and an adapter that loses its settings. Like ElmProtocolTest.
 */
public class ElmLongRunTest {

    @After
    public void tearDown() {
        BTELMAsyncTask.setPausaMain(false);
        BTELMAsyncTask.backGroundMode = false;
    }

    //****************************************************************************************
    // In the background
    //****************************************************************************************

    //returns the number of pauses during some passes in the background
    private static int pausesInBackground(TestElm elm, final int passes) {
        BTELMAsyncTask.backGroundMode = true;
        BTELMAsyncTask.setPausaMain(true);
        final int[] pauses = {0};
        TestTask task = new TestTask(elm) {
            private int started = 0;

            @Override
            int passesBeforePause() {
                return 3;
            }

            @Override
            void pauseInBackground() {
                pauses[0]++;
            }

            @Override
            void publishProgress(int indice, int dado) {
                super.publishProgress(indice, dado);
                if (indice == 0 && dado == 21 && ++started > passes) stop = true;
            }

            @Override
            boolean endOfCycle() {
                return false;
            }
        };
        task.doInBackground();
        return pauses[0];
    }

    //the cell warning also has to work while another app is open
    @Test
    public void readsWithoutPausesInTheBackground() {
        assertEquals(0, pausesInBackground(new TestElm(), 8));
    }

    //one missing frame does not mean that the car sleeps
    @Test
    public void aMissingFrameIsNoReasonForAPause() {
        final int[] frames = {0};
        assertEquals(0, pausesInBackground(new TestElm() {
            @Override
            String broadcastFrame(String id) {
                boolean missing = (id.equals("1F8") || id.equals("42E")) && ++frames[0] % 5 < 2;
                return missing ? null : super.broadcastFrame(id);
            }
        }, 8));
    }

    @Test
    public void pausesInTheBackgroundWhileTheCarSleeps() {
        CarWithoutFrames car = new CarWithoutFrames();
        car.asleep = true;
        assertTrue(pausesInBackground(car, 8) > 0);
    }


    //****************************************************************************************
    // An adapter that loses its settings
    //****************************************************************************************

    //The frames of this one come with the header and spaces, until it is set up again
    private static class ForgetfulElm extends TestElm {

        boolean forgotten = false;
        boolean setUpHelps = true;

        @Override
        String answer(String text) {
            if (text.equals("atws") && setUpHelps) forgotten = false;
            return super.answer(text);
        }

        @Override
        String broadcastFrame(String id) {
            String frame = super.broadcastFrame(id);
            return forgotten && frame != null ? id + frame.replaceAll("(..)", " $1") + " " : frame;
        }
    }

    //the adapter forgets its settings after the first pass
    private static TestTask runForgetful(final ForgetfulElm adapter, final int passes) {
        TestTask task = new TestTask(adapter) {
            private int started = 0;

            @Override
            void publishProgress(int indice, int dado) {
                super.publishProgress(indice, dado);
                if (indice != 0 || dado != 21) return;
                if (++started == 2) {
                    adapter.forgotten = true;
                    adapter.commands.clear();
                }
                if (started > passes) stop = true;
            }

            @Override
            boolean endOfCycle() {
                return false;
            }
        };
        task.doInBackground();
        return task;
    }

    @Test
    public void setsUpAnAdapterAgainThatLostItsSettings() {
        ForgetfulElm elm = new ForgetfulElm();
        TestTask task = runForgetful(elm, 5);
        assertEquals(1, Collections.frequency(elm.commands, "atws"));
        assertFalse(elm.requests().isEmpty());
        assertEquals(Integer.valueOf(2), task.value(1));
        //the user did nothing and need not know
        assertEquals(1, Collections.frequency(task.messages, "Connected to ELM327"));
    }

    //otherwise the app would do nothing else
    @Test
    public void doesNotSetUpTheAdapterAllTheTime() {
        ForgetfulElm elm = new ForgetfulElm();
        elm.setUpHelps = false;
        runForgetful(elm, 10);
        assertEquals(1, Collections.frequency(elm.commands, "atws"));
        assertTrue(elm.requests().isEmpty());
    }

    @Test
    public void connectsAgainIfTheAdapterCannotBeSetUpAgain() {
        final List<ForgetfulElm> transports = new ArrayList<ForgetfulElm>();
        TestTask task = new TestTask(null) {
            private int started = 0;

            @Override
            ElmTransport createTransport() {
                ForgetfulElm elm = new ForgetfulElm() {
                    @Override
                    String answer(String text) {
                        String answer = super.answer(text);
                        return text.equals("ats0") && commands.indexOf("ats0") < commands.size() - 1
                                ? "?\r\r>" : answer;
                    }
                };
                transports.add(elm);
                return elm;
            }

            @Override
            void publishProgress(int indice, int dado) {
                super.publishProgress(indice, dado);
                if (indice == 0 && dado == 21 && ++started == 2) transports.get(0).forgotten = true;
                if (started > 20) stop = true;
            }

            @Override
            boolean endOfCycle() {
                return transports.size() > 1;
            }
        };
        task.doInBackground();
        assertEquals(2, transports.size());
        assertFalse(transports.get(1).requests().isEmpty());
    }

    @Test
    public void knowsTheFormatOfAnAdapterWithoutTheSettings() {
        //header and spaces, only one of them, echo
        assertTrue(BTELMAsyncTask.isForeignFormat("1F8", "1F8 00 00 FF FF FE 18 00 2F "));
        assertTrue(BTELMAsyncTask.isForeignFormat("1F8", "1F80000FFFFFE18002F"));
        assertTrue(BTELMAsyncTask.isForeignFormat("42E", "42E0011223344"));
        assertTrue(BTELMAsyncTask.isForeignFormat("1F8", "00 00 FF FF FE 18 00 2F "));
        assertTrue(BTELMAsyncTask.isForeignFormat("1F8", "atma"));

        assertFalse(BTELMAsyncTask.isForeignFormat("1F8", "0000FFFFFE18002F"));
        assertFalse(BTELMAsyncTask.isForeignFormat("1F8", "1F800000FFFFFE18"));
        for (String line : new String[]{"", "STOPPED", "NO DATA", "CAN ERROR", "BUFFER FULL", "?", ">"}) {
            assertFalse(line, BTELMAsyncTask.isForeignFormat("1F8", line));
        }
    }
}
