package com.mikebrucker.bruckerr;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Settings' Manage tabs list. */
final class TabOrderAdapter extends RecyclerView.Adapter<TabOrderAdapter.Holder> {

    private final Context context;
    private final List<Service> order;
    private final ItemTouchHelper dragger;
    private Consumer<Service> onEdit;
    private Consumer<Service> onDelete;

    TabOrderAdapter(Context context, RecyclerView list) {
        this.context = context;
        this.order = new ArrayList<>(Service.all(context));
        this.dragger = new ItemTouchHelper(
            new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
                @Override
                public boolean onMove(@NonNull RecyclerView view, @NonNull RecyclerView.ViewHolder from, @NonNull RecyclerView.ViewHolder to) {
                    Collections.swap(order, from.getBindingAdapterPosition(), to.getBindingAdapterPosition());
                    notifyItemMoved(from.getBindingAdapterPosition(), to.getBindingAdapterPosition());
                    return true;
                }

                @Override
                public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {}
            }
        );
        dragger.attachToRecyclerView(list);
    }

    void setOnEdit(Consumer<Service> onEdit) {
        this.onEdit = onEdit;
    }

    void setOnDelete(Consumer<Service> onDelete) {
        this.onDelete = onDelete;
    }

    void remove(Service service) {
        int position = order.indexOf(service);
        order.remove(position);
        notifyItemRemoved(position);
    }

    /** edited may be a new tab that replaced old. */
    void update(Service old, Service edited) {
        int position = order.indexOf(old);
        order.set(position, edited);
        notifyItemChanged(position);
    }

    List<Service> order() {
        return order;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.reorder_item, parent, false));
    }

    // The handle drags at once; elsewhere a long press drags and a tap edits.
    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Service service = order.get(position);
        holder.icon.setImageDrawable(service.icon(context));
        holder.name.setText(service.label(context));
        String host = service.shownHost(context);
        holder.port.setText(host == null ? String.valueOf(service.port(context)) : context.getString(R.string.host_port, host, service.port(context)));
        holder.itemView.setOnClickListener(view -> onEdit.accept(service));
        holder.delete.setOnClickListener(view -> onDelete.accept(service));
        holder.handle.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                dragger.startDrag(holder);
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return order.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {

        final ImageView handle;
        final ImageView icon;
        final TextView name;
        final TextView port;
        final View delete;

        Holder(View view) {
            super(view);
            handle = view.findViewById(R.id.handle);
            icon = view.findViewById(R.id.icon);
            name = view.findViewById(R.id.name);
            port = view.findViewById(R.id.port);
            delete = view.findViewById(R.id.delete);
        }
    }
}
