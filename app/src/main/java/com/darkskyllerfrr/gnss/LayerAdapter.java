package com.darkskyllerfrr.gnss;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import java.util.List;

public class LayerAdapter extends ArrayAdapter<MapLayer> {
    public interface OnLayersChangedListener {
        void onLayersChanged();
    }

    private final OnLayersChangedListener listener;

    public LayerAdapter(Context context, List<MapLayer> layers, OnLayersChangedListener listener) {
        super(context, 0, layers);
        this.listener = listener;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(getContext()).inflate(R.layout.layer_row, parent, false);
        }
        MapLayer layer = getItem(position);
        if (layer == null) {
            return view;
        }
        TextView nameText = view.findViewById(R.id.layerNameText);
        TextView detailsText = view.findViewById(R.id.layerDetailsText);
        CheckBox visibleCheckBox = view.findViewById(R.id.layerVisibleCheckBox);
        Button deleteButton = view.findViewById(R.id.layerDeleteButton);
        nameText.setText(layer.name);
        detailsText.setText(getContext().getString(
                R.string.layer_details,
                layer.points.size(),
                layer.lines.size(),
                layer.polygons.size()
        ));
        visibleCheckBox.setChecked(layer.visible);
        visibleCheckBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            layer.visible = isChecked;
            listener.onLayersChanged();
        });
        deleteButton.setOnClickListener(v -> {
            remove(layer);
            listener.onLayersChanged();
        });
        return view;
    }
}
