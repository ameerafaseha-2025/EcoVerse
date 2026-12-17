package com.example.umecoverse;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ArticleAdapter extends RecyclerView.Adapter<ArticleAdapter.ArticleViewHolder> {

    private List<Article> articleList;

    public ArticleAdapter(List<Article> articleList) {
        this.articleList = articleList;
    }

    @NonNull
    @Override
    public ArticleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_article, parent, false);

        return new ArticleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ArticleViewHolder holder, int position) {

        Article article = articleList.get(position);

        holder.tvTitle.setText(article.getTitle());
        holder.tvPreview.setText(article.getPreview());
        holder.tvSdgTag.setText(article.getSdgTag());

        holder.btnReadArticle.setOnClickListener(v -> {

            new AlertDialog.Builder(holder.itemView.getContext())
                    .setTitle(article.getTitle())
                    .setMessage(article.getContent())
                    .setPositiveButton("Close", (dialog, which) -> dialog.dismiss())
                    .show();

        });
    }

    @Override
    public int getItemCount() {
        return articleList.size();
    }

    public static class ArticleViewHolder extends RecyclerView.ViewHolder {

        TextView tvTitle, tvPreview, tvSdgTag;
        Button btnReadArticle;

        public ArticleViewHolder(@NonNull View itemView) {
            super(itemView);

            tvTitle = itemView.findViewById(R.id.tvArticleTitle);
            tvPreview = itemView.findViewById(R.id.tvArticlePreview);
            tvSdgTag = itemView.findViewById(R.id.tvSdgTag);
            btnReadArticle = itemView.findViewById(R.id.btnReadArticle);
        }
    }
}
