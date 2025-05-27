package com.example.emsismartpresence;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import java.util.HashMap;
import java.util.Map;

public class DocumentPagerAdapter extends FragmentStateAdapter {

    private final Map<Integer, Fragment> fragmentMap = new HashMap<>();

    public DocumentPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
        super(fragmentActivity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        Fragment fragment;
        switch (position) {
            case 0:
                fragment = DocumentListFragment.newInstance(Document.TYPE_TEACHING_STATE);
                break;
            case 1:
                fragment = DocumentListFragment.newInstance(Document.TYPE_COURSE_MATERIAL);
                break;
            case 2:
                fragment = DocumentListFragment.newInstance(Document.TYPE_OTHER);
                break;
            default:
                fragment = DocumentListFragment.newInstance(Document.TYPE_OTHER);
        }

        // Store fragment reference
        fragmentMap.put(position, fragment);
        return fragment;
    }

    @Override
    public int getItemCount() {
        return 3;
    }

    // Method to get fragment by position
    public Fragment getFragment(int position) {
        return fragmentMap.get(position);
    }

    // Method to refresh a specific tab
    public void refreshTab(int position) {
        Fragment fragment = fragmentMap.get(position);
        if (fragment instanceof DocumentListFragment) {
            ((DocumentListFragment) fragment).refreshDocuments();
        }
    }
}