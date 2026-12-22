package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.io.IOException;
import java.nio.file.*;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

public interface TicketAttachmentContractService {
  public Map<String, Object> internalTicketAttachmentStorage();

  public Map<String, Object> attach( long ticketId, long actor, String fieldKey, MultipartFile file);

  public byte[] attachment(long ticketId, long attachmentId, long actor);

  public void deleteAttachment(long ticketId, long attachmentId, long actor);
}
