package pt.alexmol.fluencezespy;

import android.content.Context;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentPagerAdapter;
import android.util.SparseArray;
import android.view.ViewGroup;

import java.util.Locale;

/**
 * A FragmentPagerAdapter that returns a fragment corresponding to one of
 * the primary sections of the app.
 */
class MyPagerAdapter extends FragmentPagerAdapter {

    //from left to right
    private static final int[] PAGES = {MainActivity.PAGE_DRIVING, MainActivity.PAGE_GENERAL, MainActivity.PAGE_BATTERY,
            MainActivity.PAGE_JOURNAL};

    private final MainActivity myPagerAdapter;
    //by page, not by position
    private final SparseArray<Fragment> registeredFragments = new SparseArray<Fragment>();

    public MyPagerAdapter(MainActivity MyPagerAdapter, Context c, FragmentManager fm) {
        super(fm);
        myPagerAdapter = MyPagerAdapter;
        Context c1 = c;
    }

    @Override
    public Fragment getItem(int position) {
        int page = PAGES[position];
        Fragment fragment = null;
        if (page == MainActivity.PAGE_BATTERY) {
            fragment = new Page0();
        }
        if (page == MainActivity.PAGE_GENERAL) {
            fragment = new Page1();
        }
        if (page == MainActivity.PAGE_DRIVING) {
            fragment = new Page2();
        }
        if (page == MainActivity.PAGE_JOURNAL) {
            fragment = new Page3();
        }

        return fragment;
    }

    @Override
    public int getCount() {
        return PAGES.length;
    }

    //so that a restored fragment is not taken for another page
    @Override
    public long getItemId(int position) {
        return PAGES[position];
    }

    @Override
    public CharSequence getPageTitle(int position) {
        switch (PAGES[position]) {
            case MainActivity.PAGE_BATTERY:
                return myPagerAdapter.getString(R.string.title_section0).toUpperCase();
            case MainActivity.PAGE_GENERAL:
                return myPagerAdapter.getString(R.string.title_section1).toUpperCase();
            case MainActivity.PAGE_DRIVING:
                return myPagerAdapter.getString(R.string.title_section2).toUpperCase();
            case MainActivity.PAGE_JOURNAL:
                return myPagerAdapter.getString(R.string.title_section3).toUpperCase(Locale.US);
        }
        return null;
    }

    @Override
    public Object instantiateItem(ViewGroup container, int position) {
        Fragment fragment = (Fragment) super.instantiateItem(container, position);
        registeredFragments.put(PAGES[position], fragment);
        return fragment;
    }

    @Override
    public void destroyItem(ViewGroup container, int position, Object object) {
        registeredFragments.remove(PAGES[position]);
        super.destroyItem(container, position, object);
    }

    int positionOf(int page) {
        for (int i = 0; i < PAGES.length; i++) if (PAGES[i] == page) return i;
        throw new IllegalArgumentException("No such page: " + page);
    }

    public Fragment getRegisteredFragment(int page) {
        return registeredFragments.get(page);
    }


}
