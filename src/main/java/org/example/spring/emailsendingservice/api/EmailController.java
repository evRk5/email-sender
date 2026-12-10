package org.example.spring.emailsendingservice.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.spring.emailsendingservice.common.endpoints.EmailEndpoints;
import org.example.spring.emailsendingservice.common.exceptions.InvalidEmailSortException;
import org.example.spring.emailsendingservice.dto.email.CreateEmailRequestDTO;
import org.example.spring.emailsendingservice.dto.email.EmailResponseDTO;
import org.example.spring.emailsendingservice.dto.email.EmailPageResponse;
import org.example.spring.emailsendingservice.service.EmailService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import java.util.Set;

@RestController
@RequestMapping(EmailEndpoints.BASE)
@RequiredArgsConstructor
@Tag(name = "Emails")
public class EmailController {

    private static final Set<String> SORT_FIELDS = Set.of("id", "date", "status", "to", "from", "subject");
    private final EmailService emailService;

    @GetMapping(EmailEndpoints.ID)
    @Operation(summary = "Get email by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Email found by ID"),
            @ApiResponse(responseCode = "404", description = "Email not found by ID"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token"),
            @ApiResponse(responseCode = "403", description = "Missing email read role")
    })
    public ResponseEntity<EmailResponseDTO> getEmail(@PathVariable Long id) {
        EmailResponseDTO emailResponseDTO = emailService.getEmailById(id);
        return ResponseEntity.ok(emailResponseDTO);
    }

    @GetMapping
    @Operation(summary = "List emails")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Emails found"),
            @ApiResponse(responseCode = "400", description = "Unsupported sort field"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token"),
            @ApiResponse(responseCode = "403", description = "Missing email read role")
    })
    public ResponseEntity<EmailPageResponse> getAllEmails(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort.stream().anyMatch(order -> !SORT_FIELDS.contains(order.getProperty()))) {
            throw new InvalidEmailSortException(sort.stream()
                    .filter(order -> !SORT_FIELDS.contains(order.getProperty()))
                    .findFirst().map(Sort.Order::getProperty).orElse("unknown"));
        }
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return ResponseEntity.ok(EmailPageResponse.from(emailService.getAllEmails(
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort))));
    }
    @PostMapping
    @Operation(summary = "Send an email", description = "Creates an email and submits it to the SMTP relay.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            description = "Request DTO",
            required = true,
            content = @Content(schema = @Schema(implementation = CreateEmailRequestDTO.class))
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Email accepted by the SMTP relay"),
            @ApiResponse(responseCode = "400", description = "Incorrect input data"),
            @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token"),
            @ApiResponse(responseCode = "403", description = "Missing email send role"),
            @ApiResponse(responseCode = "502", description = "SMTP relay acceptance could not be confirmed")
    })
    public ResponseEntity<EmailResponseDTO> createEmail(
            @Valid @RequestBody CreateEmailRequestDTO request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(emailService.sendEmail(request));
    }
}
