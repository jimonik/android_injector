package com.jimo.app.script;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.google.android.material.tabs.TabLayoutMediator;
import com.jimo.app.databinding.FragmentScriptsBinding;

public class ScriptsFragment extends Fragment {

    private FragmentScriptsBinding bind;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        bind = FragmentScriptsBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        bind.scriptViewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                return position == 0 ? new DefaultScriptsFragment() : new UserScriptsFragment();
            }

            @Override
            public int getItemCount() {
                return 2;
            }
        });
        bind.scriptViewPager.setUserInputEnabled(true);
        new TabLayoutMediator(bind.scriptTabLayout, bind.scriptViewPager, (tab, position) -> {
            tab.setText(position == 0 ? "默认脚本" : "用户脚本");
        }).attach();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }
}
