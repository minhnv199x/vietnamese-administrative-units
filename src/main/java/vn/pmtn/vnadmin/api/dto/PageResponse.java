package vn.pmtn.vnadmin.api.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;
import org.springframework.data.domain.Page;

@JsonPropertyOrder({"page", "size", "totalElements", "totalPages", "data"})
public class PageResponse<T> {

    private final int page;
    private final int size;
    private final long totalElements;
    private final int totalPages;
    private final List<T> data;

    public PageResponse(List<T> data, int page, int size, long totalElements, int totalPages) {
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
        this.data = data;
    }

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public List<T> getData() {
        return data;
    }
}
