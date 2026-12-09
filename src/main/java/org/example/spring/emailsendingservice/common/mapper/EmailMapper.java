package org.example.spring.emailsendingservice.common.mapper;

import org.example.spring.emailsendingservice.dto.email.EmailResponseDTO;
import org.example.spring.emailsendingservice.model.Email;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.example.spring.emailsendingservice.dto.email.CreateEmailRequestDTO;

@Mapper(componentModel = "spring")
public interface EmailMapper {
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "from", ignore = true)
    @Mapping(target = "date", ignore = true)
    @Mapping(target = "status", ignore = true)
    Email toEntity(CreateEmailRequestDTO request);
    @Mapping(source = "to", target = "recipient")
    @Mapping(source = "from", target = "sender")
    EmailResponseDTO toResponseDTO(Email email);
}
