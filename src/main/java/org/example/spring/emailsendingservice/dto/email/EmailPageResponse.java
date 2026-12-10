package org.example.spring.emailsendingservice.dto.email;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

public record EmailPageResponse(
        List<EmailResponseDTO> content,
        PageRequestDetails pageable,
        long totalElements,
        int totalPages,
        boolean last,
        int size,
        int number,
        SortDetails sort,
        int numberOfElements,
        boolean first,
        boolean empty
) {
    public EmailPageResponse {
        content = List.copyOf(content);
    }

    public static EmailPageResponse from(Page<EmailResponseDTO> page) {
        var pageable = page.getPageable();
        var sorting = SortDetails.from(page.getSort());
        var request = new PageRequestDetails(pageable.getPageNumber(), pageable.getPageSize(), sorting,
                pageable.getOffset(), pageable.isPaged(), pageable.isUnpaged());

        return new EmailPageResponse(page.getContent(), request, page.getTotalElements(),
                page.getTotalPages(), page.isLast(), page.getSize(), page.getNumber(), sorting,
                page.getNumberOfElements(), page.isFirst(), page.isEmpty());
    }

    public record PageRequestDetails(int pageNumber, int pageSize, SortDetails sort, long offset,
                                     boolean paged, boolean unpaged) {
    }

    public record SortDetails(boolean empty, boolean sorted, boolean unsorted) {
        private static SortDetails from(Sort sort) {
            return new SortDetails(sort.isEmpty(), sort.isSorted(), sort.isUnsorted());
        }
    }
}
