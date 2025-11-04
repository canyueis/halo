package run.halo.app.extension.search;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import run.halo.app.core.extension.content.Post;

@Document(indexName = "halo-posts")
public class PostDocument {

    @Id
    private String id;

    @Field(type = FieldType.Keyword)
    private String slug;

    @Field(type = FieldType.Text)
    private String title;

    @Field(type = FieldType.Text)
    private String excerpt;

    @Field(type = FieldType.Text)
    private String content;

    @Field(type = FieldType.Keyword)
    private List<String> tags;

    @Field(type = FieldType.Keyword)
    private List<String> categories;

    @Field(type = FieldType.Keyword)
    private String owner;

    @Field(type = FieldType.Date)
    private Instant publishTime;

    @Field(type = FieldType.Boolean)
    private Boolean published;

    public static PostDocument fromPost(Post post) {
        var d = new PostDocument();
        var meta = post.getMetadata();
        if (meta != null) {
            d.id = meta.getName();
        }
        var spec = post.getSpec();
        if (spec != null) {
            d.title = spec.getTitle();
            d.slug = spec.getSlug();
            if (spec.getExcerpt() != null) {
                d.excerpt = spec.getExcerpt().getRaw();
            }
            d.tags = spec.getTags();
            d.categories = spec.getCategories();
            d.owner = spec.getOwner();
            d.publishTime = spec.getPublishTime();
            d.published = spec.getPublish();
        }
        // content field is intentionally left blank here because core stores snapshots elsewhere.
        d.content = null;
        return d;
    }

    // getters/setters omitted for brevity (Spring Data can use field access)
}
