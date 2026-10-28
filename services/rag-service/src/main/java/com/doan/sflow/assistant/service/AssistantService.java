package com.doan.sflow.assistant.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.tenancy.TenantContext;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.Executor;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
public class AssistantService {
  private static final int MAX_FILE_BYTES = 20 * 1024 * 1024;
  private final JdbcTemplate jdbc;
  private final ObjectMapper mapper;
  private final RestClient http;
  private final SecretKeySpec encryptionKey;
  private final Executor reindexExecutor;

  public AssistantService(
      JdbcTemplate jdbc,
      ObjectMapper mapper,
      @Value("${sflow.security.jwt-secret-base64}") String secret,
      @org.springframework.beans.factory.annotation.Qualifier("assistantReindexExecutor")
          Executor reindexExecutor) {
    this.jdbc = jdbc;
    this.mapper = mapper;
    this.http = RestClient.create();
    this.reindexExecutor = reindexExecutor;
    try {
      byte[] root = Base64.getDecoder().decode(secret);
      this.encryptionKey =
          new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(root), "AES");
    } catch (Exception ex) {
      throw new IllegalStateException("Unable to derive assistant configuration key", ex);
    }
  }

  public Map<String, Object> documents(long actor, int page, int size, String q, String status) {
    require(actor, "KNOWLEDGE_MANAGE");
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q + "%";
    String where =
        " where (?::text is null or status=?) and (?::text is null or lower(title) like lower(?) or"
            + " lower(file_name) like lower(?))";
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select d.id,d.title as \"docName\",d.file_type as \"fileType\",d.file_size as"
                + " \"fileSize\",d.scope as scope,d.status,d.indexed_at as"
                + " \"indexedAt\",d.error_message as \"errorMessage\",d.uploaded_by as"
                + " \"uploadedBy\",(select count(*) from knowledge_chunks c where"
                + " c.document_id=d.id) as \"chunkCount\" from knowledge_documents d"
                + where
                + " order by created_at desc,id desc limit ? offset ?",
            status,
            status,
            q,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from knowledge_documents" + where,
            Long.class,
            status,
            status,
            q,
            like,
            like);
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put(
        "total", jdbc.queryForObject("select count(*) from knowledge_documents", Long.class));
    summary.put(
        "indexed",
        jdbc.queryForObject(
            "select count(*) from knowledge_documents where status='INDEXED'", Long.class));
    summary.put(
        "processing",
        jdbc.queryForObject(
            "select count(*) from knowledge_documents where status='PENDING'", Long.class));
    summary.put(
        "failed",
        jdbc.queryForObject(
            "select count(*) from knowledge_documents where status='FAILED'", Long.class));
    Map<String, Object> subscription = activeSubscription();
    summary.put("packageName", subscription.get("package_name"));
    summary.put(
        "chunkUsed", jdbc.queryForObject("select count(*) from knowledge_chunks", Long.class));
    summary.put("chunkLimit", null);
    summary.put(
        "aiCallUsed",
        jdbc.queryForObject(
            "select count(*) from chat_messages where role='USER'"
                + " and date_trunc('month',created_at)=date_trunc('month',now())",
            Long.class));
    summary.put("aiCallLimit", subscription.get("max_ai_calls_per_month"));
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .summary(summary)
            .build());
  }

  public Map<String, Object> document(long id, long actor) {
    Map<String, Object> d =
        one(
            "select id,title as \"docName\",description,file_name as \"fileName\",file_type as"
                + " \"fileType\",file_size as \"fileSize\",scope,status,error_message as"
                + " \"errorMessage\",indexed_at as \"indexedAt\",uploaded_by as"
                + " \"uploadedBy\",created_at as \"createdAt\",updated_at as \"updatedAt\" from"
                + " knowledge_documents where id=?",
            id);
    if (!hasPermission(actor, "KNOWLEDGE_MANAGE")
        && (!hasPermission(actor, "KNOWLEDGE_QUERY")
            || (!Objects.equals(d.get("scope"), "ALL")
                && !Objects.equals(d.get("scope"), "USER:" + actor))))
      throw error("MSG-32", "Không tìm thấy tài liệu", HttpStatus.NOT_FOUND);
    return d;
  }

  public Map<String, Object> processingStatus(long id, long actor) {
    document(id, actor);
    List<Map<String, Object>> runs =
        jdbc.queryForList(
            "select id,status,error_message as \"errorMessage\",started_at as \"startedAt\","
                + "completed_at as \"completedAt\",created_at as \"createdAt\""
                + " from knowledge_processing_runs where document_id=? order by created_at desc"
                + " limit 1",
            id);
    if (runs.isEmpty()) {
      throw error("MSG-32", "Chưa có lần xử lý tài liệu", HttpStatus.NOT_FOUND);
    }
    return runs.getFirst();
  }

  private Map<String, Object> document(long id) {
    return one(
        "select id,title as \"docName\",description,file_name as \"fileName\",file_type as"
            + " \"fileType\",file_size as \"fileSize\",scope,status,error_message as"
            + " \"errorMessage\",indexed_at as \"indexedAt\",uploaded_by as"
            + " \"uploadedBy\",created_at as \"createdAt\",updated_at as \"updatedAt\" from"
            + " knowledge_documents where id=?",
        id);
  }

  @Transactional
  public Map<String, Object> upload(
      long actor, String title, String description, String scope, MultipartFile file) {
    return upload(actor, title, description, scope, file, null, null);
  }

  @Transactional
  public Map<String, Object> upload(
      long actor,
      String title,
      String description,
      String scope,
      MultipartFile file,
      Long formId,
      Long ticketId) {
    validateFile(file);
    require(actor, "KNOWLEDGE_MANAGE");
    ensureStorageAvailable(file.getSize());
    String normalizedScope = scope == null || scope.isBlank() ? "ALL" : scope.trim();
    if (title == null || title.isBlank() || title.length() > 255)
      throw error(
          "MSG-58", "Tiêu đề tài liệu là bắt buộc và tối đa 255 ký tự", HttpStatus.BAD_REQUEST);
    if (!normalizedScope.equals("ALL") && !normalizedScope.matches("USER:[0-9]+"))
      throw error("MSG-58", "Phạm vi phải là ALL hoặc USER:{id}", HttpStatus.BAD_REQUEST);
    try {
      byte[] bytes = file.getBytes();
      String filename = Objects.requireNonNullElse(file.getOriginalFilename(), "document.txt");
      jdbc.update(
          "insert into"
              + " knowledge_documents(title,description,file_name,file_path,file_type,file_size,file_content,scope,status,uploaded_by)"
              + " values(?,?,?, ?,?,?,?,?,'PENDING',?)",
          title.trim(),
          description,
          filename,
          "db://knowledge",
          file.getContentType(),
          bytes.length,
          bytes,
          normalizedScope,
          actor);
      Long id =
          jdbc.queryForObject(
              "select currval(pg_get_serial_sequence('knowledge_documents','id'))", Long.class);
      linkDocument(Objects.requireNonNull(id), formId, ticketId);
      reindex(id, actor);
      return document(id);
    } catch (java.io.IOException ex) {
      throw error("MSG-58", "Không đọc được tệp", HttpStatus.BAD_REQUEST);
    }
  }

  @Transactional
  public Map<String, Object> updateDocument(long id, long actor, Map<String, Object> req) {
    require(actor, "KNOWLEDGE_MANAGE");
    Map<String, Object> existing = document(id);
    if (req == null) req = Map.of();
    Object title = req.getOrDefault("title", req.getOrDefault("docName", existing.get("docName")));
    if (title == null || title.toString().isBlank() || title.toString().length() > 255)
      throw error(
          "MSG-58", "Tiêu đề tài liệu là bắt buộc và tối đa 255 ký tự", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update knowledge_documents set title=?,description=?,updated_at=now() where id=?",
        title.toString().trim(),
        req.getOrDefault("description", existing.get("description")),
        id);
    return document(id);
  }

  @Transactional
  public Map<String, Object> updateScope(long id, long actor, String scope) {
    require(actor, "KNOWLEDGE_MANAGE");
    if (scope == null || !(scope.equals("ALL") || scope.matches("USER:[0-9]+")))
      throw error("MSG-58", "Phạm vi phải là ALL hoặc USER:{id}", HttpStatus.BAD_REQUEST);
    jdbc.update("update knowledge_documents set scope=?,updated_at=now() where id=?", scope, id);
    return document(id);
  }

  @Transactional
  public Map<String, Object> replaceFile(long id, long actor, MultipartFile file) {
    require(actor, "KNOWLEDGE_MANAGE");
    validateFile(file);
    one("select id from knowledge_documents where id=?", id);
    try {
      jdbc.update(
          "update knowledge_documents set"
              + " file_name=?,file_type=?,file_size=?,file_content=?,generation=generation+1,"
              + "status='PENDING',error_message=null,updated_at=now()"
              + " where id=?",
          file.getOriginalFilename(),
          file.getContentType(),
          file.getSize(),
          file.getBytes(),
          id);
      return reindex(id, actor);
    } catch (java.io.IOException e) {
      throw error("MSG-58", "Không đọc được tệp", HttpStatus.BAD_REQUEST);
    }
  }

  @Transactional
  public Map<String, Object> reindex(long id, long actor) {
    require(actor, "KNOWLEDGE_MANAGE");
    one("select id from knowledge_documents where id=?", id);
    jdbc.update(
        "update knowledge_documents set status='PENDING',error_message=null,updated_at=now()"
            + " where id=?",
        id);
    Long runId =
        jdbc.queryForObject(
            "insert into knowledge_processing_runs(document_id,status) values(?,'QUEUED')"
                + " returning id",
            Long.class,
            id);
    scheduleReindex(id, Objects.requireNonNull(runId), TenantContext.current());
    return document(id);
  }

  private void scheduleReindex(long documentId, long runId, String tenant) {
    Runnable task =
        () -> {
          String previousTenant = TenantContext.current();
          try {
            if (tenant != null) {
              TenantContext.set(tenant);
            }
            reindexNow(documentId, runId);
          } finally {
            if (previousTenant == null) {
              TenantContext.clear();
            } else {
              TenantContext.set(previousTenant);
            }
          }
        };
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              reindexExecutor.execute(task);
            }
          });
    } else {
      reindexExecutor.execute(task);
    }
  }

  private void reindexNow(long documentId, long runId) {
    jdbc.update(
        "update knowledge_processing_runs set status='RUNNING',started_at=now() where id=?", runId);
    try {
      Map<String, Object> document =
          one("select id,file_name,file_content from knowledge_documents where id=?", documentId);
      String content =
          extract((byte[]) document.get("file_content"), (String) document.get("file_name"));
      List<String> documentChunks = chunks(content);
      jdbc.update("delete from knowledge_chunks where document_id=?", documentId);
      for (int i = 0; i < documentChunks.size(); i++) {
        List<Double> vector = embed(documentChunks.get(i));
        jdbc.update(
            "insert into knowledge_chunks(document_id,content,embedding,chunk_index)"
                + " values(?,?,?::vector,?)",
            documentId,
            documentChunks.get(i),
            vectorLiteral(vector),
            i);
      }
      jdbc.update(
          "update knowledge_documents set"
              + " status='INDEXED',error_message=null,indexed_at=now(),updated_at=now() where id=?",
          documentId);
      jdbc.update(
          "update knowledge_processing_runs set status='SUCCEEDED',completed_at=now() where id=?",
          runId);
    } catch (RuntimeException ex) {
      jdbc.update("delete from knowledge_chunks where document_id=?", documentId);
      jdbc.update(
          "update knowledge_documents set status='FAILED',error_message=?,updated_at=now() where"
              + " id=?",
          safeMessage(ex),
          documentId);
      jdbc.update(
          "update knowledge_processing_runs set status='FAILED',error_message=?,completed_at=now()"
              + " where id=?",
          safeMessage(ex),
          runId);
    }
  }

  public byte[] file(long id, long actor) {
    Map<String, Object> d =
        one("select file_content,scope from knowledge_documents where id=?", id);
    boolean manage = hasPermission(actor, "KNOWLEDGE_MANAGE");
    if (!manage) {
      require(actor, "KNOWLEDGE_QUERY");
      if (!Objects.equals(d.get("scope"), "ALL")
          && !Objects.equals(d.get("scope"), "USER:" + actor))
        throw error("MSG-32", "Không tìm thấy tài liệu", HttpStatus.NOT_FOUND);
    }
    return (byte[]) d.get("file_content");
  }

  @Transactional
  public void deleteDocument(long id, long actor) {
    require(actor, "KNOWLEDGE_MANAGE");
    document(id);
    jdbc.update("delete from knowledge_documents where id=?", id);
  }

  public Map<String, Object> config(long actor) {
    require(actor, "KNOWLEDGE_MANAGE");
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select (api_key_encrypted is not null) as \"hasKey\",updated_at as \"updatedAt\" from"
                + " assistant_configs where id=1");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put(
        "mode",
        rows.isEmpty() || !Boolean.TRUE.equals(rows.getFirst().get("hasKey"))
            ? "PLATFORM_KEY"
            : "TENANT_KEY");
    result.put("maskedKey", null);
    result.put("updatedAt", rows.isEmpty() ? null : rows.getFirst().get("updatedAt"));
    return result;
  }

  @Transactional
  public Map<String, Object> saveConfig(long actor, Map<String, Object> req) {
    require(actor, "KNOWLEDGE_MANAGE");
    if (req == null) req = Map.of();
    String model = Objects.toString(req.getOrDefault("modelName", "gemini-2.0-flash"));
    if (!model.matches("[A-Za-z0-9._-]{3,100}"))
      throw error("MSG-58", "Tên model không hợp lệ", HttpStatus.BAD_REQUEST);
    String key =
        req.get("apiKey") instanceof String s && !s.isBlank() ? encrypt(s) : currentEncryptedKey();
    Double temperature = req.get("temperature") instanceof Number n ? n.doubleValue() : 0.7;
    Integer maxTokens = req.get("maxTokens") instanceof Number n ? n.intValue() : 2048;
    if (temperature < 0 || temperature > 2 || maxTokens < 1 || maxTokens > 8192)
      throw error("MSG-58", "Tham số model ngoài giới hạn", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "insert into"
            + " assistant_configs(id,api_key_encrypted,model_name,system_prompt,temperature,max_tokens,updated_by,updated_at)"
            + " values(1,?,?,?, ?,?,?,now()) on conflict(id) do update set"
            + " api_key_encrypted=excluded.api_key_encrypted,model_name=excluded.model_name,system_prompt=excluded.system_prompt,temperature=excluded.temperature,max_tokens=excluded.max_tokens,updated_by=excluded.updated_by,updated_at=now()",
        key,
        model,
        req.getOrDefault(
            "systemPrompt",
            "Answer in Vietnamese, using only the supplied tenant knowledge when relevant."),
        temperature,
        maxTokens,
        actor);
    return config(actor);
  }

  @Transactional
  public void deleteConfig(long actor) {
    require(actor, "KNOWLEDGE_MANAGE");
    jdbc.update("delete from assistant_configs where id=1");
  }

  public Map<String, Object> testConfig(long actor) {
    return testConfig(actor, null);
  }

  public Map<String, Object> testConfig(long actor, String suppliedKey) {
    require(actor, "KNOWLEDGE_MANAGE");
    long started = System.nanoTime();
    try {
      if (suppliedKey != null && !suppliedKey.isBlank())
        embedWithKey("SFLOW connection check", suppliedKey);
      else embed("SFLOW connection check");
      return Map.of("valid", true, "latencyMs", (System.nanoTime() - started) / 1_000_000);
    } catch (BusinessException ex) {
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("valid", false);
      result.put("latencyMs", (System.nanoTime() - started) / 1_000_000);
      return result;
    }
  }

  public Map<String, Object> sessionsPage(long actor, int page, int size, String from, String to) {
    require(actor, "KNOWLEDGE_QUERY");
    validatePage(page, size);
    String where = " where user_id=?";
    List<Object> args = new ArrayList<>(List.of(actor));
    if (from != null && !from.isBlank()) {
      where += " and created_at>=?::date";
      args.add(from);
    }
    if (to != null && !to.isBlank()) {
      where += " and created_at<?::date+interval '1 day'";
      args.add(to);
    }
    Long total =
        jdbc.queryForObject(
            "select count(*) from chat_sessions" + where, Long.class, args.toArray());
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select id,title,created_at as \"createdAt\",created_at as \"updatedAt\" from"
                + " chat_sessions"
                + where
                + " order by created_at desc limit ? offset ?",
            append(args, size, page * size));
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .quota(quota(actor))
            .build());
  }

  @Transactional
  public Map<String, Object> createSession(long actor, String title) {
    require(actor, "KNOWLEDGE_QUERY");
    jdbc.update("insert into chat_sessions(user_id,title) values(?,?)", actor, title);
    Long id =
        jdbc.queryForObject(
            "select currval(pg_get_serial_sequence('chat_sessions','id'))", Long.class);
    return one("select id,title,created_at as \"createdAt\" from chat_sessions where id=?", id);
  }

  @Transactional
  public Map<String, Object> renameSession(long id, long actor, String title) {
    session(id, actor);
    if (title == null || title.isBlank() || title.length() > 255)
      throw error("MSG-58", "Tiêu đề phiên không hợp lệ", HttpStatus.BAD_REQUEST);
    jdbc.update("update chat_sessions set title=? where id=?", title.trim(), id);
    return one(
        "select id,title,created_at as \"createdAt\",created_at as \"updatedAt\" from chat_sessions"
            + " where id=?",
        id);
  }

  @Transactional
  public void deleteSession(long id, long actor) {
    session(id, actor);
    jdbc.update("delete from chat_sessions where id=?", id);
  }

  public Map<String, Object> messagesPage(long id, long actor, int page, int size) {
    session(id, actor);
    validatePage(page, size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from chat_messages where session_id=?", Long.class, id);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select id,case when role='USER' then 'USER' else 'ASSISTANT' end as"
                + " \"senderType\",content,case when rating=1 then 'HELPFUL' when rating=2 then"
                + " 'NOT_HELPFUL' else null end as rating,created_at as \"createdAt\" from"
                + " chat_messages where session_id=? order by created_at desc,id desc limit ?"
                + " offset ?",
            id,
            size,
            page * size);
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .build());
  }

  @Transactional
  public Map<String, Object> ask(long id, long actor, String question) {
    require(actor, "KNOWLEDGE_QUERY");
    ensureAiCallAvailable();
    Map<String, Object> session = session(id, actor);
    if (question == null || question.isBlank() || question.length() > 2000)
      throw error("MSG-58", "Câu hỏi phải có từ 1 đến 2000 ký tự", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "insert into chat_messages(session_id,role,content) values(?,'USER',?)", id, question);
    long questionId =
        jdbc.queryForObject(
            "select currval(pg_get_serial_sequence('chat_messages','id'))", Long.class);
    List<Map<String, Object>> sources = retrieve(question, actor);
    GeneratedAnswer generated =
        generate(
            id, question, sources.stream().map(r -> Objects.toString(r.get("content"))).toList());
    jdbc.update(
        "insert into chat_messages(session_id,role,content,token_count) values(?,'ASSISTANT',?,?)",
        id,
        generated.text(),
        generated.totalTokens());
    long answerId =
        jdbc.queryForObject(
            "select currval(pg_get_serial_sequence('chat_messages','id'))", Long.class);
    if (session.get("title") == null)
      jdbc.update(
          "update chat_sessions set title=? where id=?",
          question.substring(0, Math.min(question.length(), 100)),
          id);
    return Map.of(
        "question",
        message(questionId, "USER", question, null),
        "answer",
        message(answerId, "ASSISTANT", generated.text(), sources));
  }

  @Transactional
  public Map<String, Object> rate(long message, long actor, String rating) {
    if (rating == null || (!rating.equals("HELPFUL") && !rating.equals("NOT_HELPFUL")))
      throw error("MSG-58", "rating không hợp lệ", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select m.id from chat_messages m join chat_sessions s on s.id=m.session_id where"
                + " m.id=? and m.role='ASSISTANT' and s.user_id=?",
            message,
            actor);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy câu trả lời", HttpStatus.NOT_FOUND);
    jdbc.update(
        "update chat_messages set rating=? where id=?", rating.equals("HELPFUL") ? 1 : 2, message);
    return message(message, "ASSISTANT", null, List.of());
  }

  public Map<String, Object> sourceAvailability(long id, long actor, long generation) {
    Map<String, Object> d =
        one(
            "select file_name as \"fileName\",scope,status,generation from knowledge_documents"
                + " where id=?",
            id);
    boolean visible =
        hasPermission(actor, "KNOWLEDGE_MANAGE")
            || (hasPermission(actor, "KNOWLEDGE_QUERY")
                && (Objects.equals(d.get("scope"), "ALL")
                    || Objects.equals(d.get("scope"), "USER:" + actor)));
    long currentGeneration = ((Number) d.getOrDefault("generation", 1)).longValue();
    if (!visible
        || !"INDEXED".equals(d.get("status"))
        || (generation > 0 && generation != currentGeneration)) return unavailableSource();
    return Map.of(
        "available",
        true,
        "scopeType",
        scopeType(Objects.toString(d.get("scope"))),
        "scopeName",
        d.get("scope"),
        "fileName",
        d.get("fileName"));
  }

  private Map<String, Object> unavailableSource() {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("available", false);
    result.put("scopeType", null);
    result.put("scopeName", null);
    result.put("fileName", null);
    return result;
  }

  public List<Map<String, Object>> relatedDocuments(long actor, Long formId, Long ticketId) {
    require(actor, "KNOWLEDGE_QUERY");
    String scope = "USER:" + actor;
    if (formId == null && ticketId == null) {
      throw error("MSG-58", "Cần cung cấp formId hoặc ticketId", HttpStatus.BAD_REQUEST);
    }
    if (formId != null) {
      Integer exists =
          jdbc.queryForObject(
              "select count(*) from form_templates where id=?", Integer.class, formId);
      if (exists == null || exists == 0) {
        throw error("MSG-32", "Không tìm thấy biểu mẫu", HttpStatus.NOT_FOUND);
      }
    }
    if (ticketId != null) {
      Integer visible =
          jdbc.queryForObject(
              "select count(*) from tickets t where t.id=? and"
                  + " (t.submitter_id=? or exists(select 1 from ticket_steps s"
                  + " where s.ticket_id=t.id and s.assignee_user_id=?))",
              Integer.class,
              ticketId,
              actor,
              actor);
      if (visible == null || visible == 0) {
        throw error(
            "MSG-32", "Không tìm thấy đơn hoặc bạn không có quyền truy cập", HttpStatus.NOT_FOUND);
      }
    }
    return jdbc.queryForList(
        "select distinct d.id as \"documentId\",d.title as \"docName\",d.file_type as"
            + " \"fileType\",c.chunk_index+1 as \"chunkSeq\",d.generation as"
            + " \"fileGeneration\",null as position,null as page,c.content as excerpt,null as"
            + " highlight,d.updated_at from knowledge_documents d join knowledge_chunks c on"
            + " c.document_id=d.id join knowledge_document_links l on l.document_id=d.id where"
            + " d.status='INDEXED' and (d.scope='ALL' or d.scope=?)"
            + " and ((?::bigint is null and ?::bigint is null)"
            + " or l.form_id=?::bigint or l.ticket_id=?::bigint) order by"
            + " d.updated_at desc,c.chunk_index limit 3",
        scope,
        formId,
        formId,
        ticketId,
        ticketId);
  }

  private void linkDocument(long documentId, Long formId, Long ticketId) {
    if (formId == null && ticketId == null) {
      return;
    }
    if (formId != null) {
      Integer exists =
          jdbc.queryForObject(
              "select count(*) from form_templates where id=?", Integer.class, formId);
      if (exists == null || exists == 0) {
        throw error("MSG-32", "Không tìm thấy biểu mẫu", HttpStatus.NOT_FOUND);
      }
    }
    if (ticketId != null) {
      Integer exists =
          jdbc.queryForObject("select count(*) from tickets where id=?", Integer.class, ticketId);
      if (exists == null || exists == 0) {
        throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
      }
    }
    jdbc.update(
        "insert into knowledge_document_links(document_id,form_id,ticket_id) values(?,?,?)"
            + " on conflict do nothing",
        documentId,
        formId,
        ticketId);
  }

  public Map<String, Object> usage(long actor, String month) {
    require(actor, "KNOWLEDGE_QUERY");
    String requested =
        month == null || month.isBlank() ? java.time.YearMonth.now().toString() : month;
    if (!requested.matches("\\d{4}-\\d{2}"))
      throw error("MSG-58", "Tháng không hợp lệ", HttpStatus.BAD_REQUEST);
    Map<String, Object> counts =
        jdbc.queryForMap(
            "select count(*) total,count(*) filter(where status='INDEXED') indexed,count(*)"
                + " filter(where status='PENDING') processing,count(*) filter(where"
                + " status='FAILED') failed,coalesce(sum(file_size),0) storage from"
                + " knowledge_documents");
    Long chunks = jdbc.queryForObject("select count(*) from knowledge_chunks", Long.class);
    List<Map<String, Object>> daily =
        jdbc.queryForList(
            "select to_char(created_at,'YYYY-MM-DD') as date,count(*) calls from chat_messages m"
                + " join chat_sessions s on s.id=m.session_id where s.user_id=? and m.role='USER'"
                + " and to_char(created_at,'YYYY-MM')=? group by 1 order by 1",
            actor,
            requested);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("month", requested);
    result.put("months", List.of(requested));
    result.put("hasData", !daily.isEmpty());
    Map<String, Object> subscription = activeSubscription();
    long aiCallUsed = daily.stream().mapToLong(r -> ((Number) r.get("calls")).longValue()).sum();
    result.put("keyMode", currentEncryptedKey() == null ? "PLATFORM_KEY" : "TENANT_KEY");
    result.put("packageName", subscription.get("package_name"));
    result.put("aiCallUsed", aiCallUsed);
    result.put("aiCallLimit", subscription.get("max_ai_calls_per_month"));
    result.put("resetDate", java.time.YearMonth.parse(requested).plusMonths(1).atDay(1).toString());
    result.put("chunkUsed", chunks == null ? 0 : chunks);
    result.put("chunkLimit", null);
    result.put("documentTotal", counts.get("total"));
    result.put("documentIndexed", counts.get("indexed"));
    result.put("documentProcessing", counts.get("processing"));
    result.put("documentFailed", counts.get("failed"));
    result.put("knowledgeStorageMb", ((Number) counts.get("storage")).doubleValue() / 1024 / 1024);
    result.put("storageLimitGb", subscription.get("storage_limit_gb"));
    Number tokenTotal =
        jdbc.queryForObject(
            "select coalesce(sum(token_count),0) from chat_messages m join chat_sessions s"
                + " on s.id=m.session_id where m.role='ASSISTANT'"
                + " and date_trunc('month',m.created_at)=date_trunc('month',to_date(?,'YYYY-MM'))",
            Number.class,
            requested);
    result.put("tokenTotal", tokenTotal == null ? 0 : tokenTotal);
    result.put(
        "tokenAveragePerCall",
        daily.isEmpty()
            ? 0
            : tokenTotal == null
                ? 0
                : tokenTotal.doubleValue()
                    / daily.stream().mapToInt(r -> ((Number) r.get("calls")).intValue()).sum());
    result.put("daily", daily);
    Number aiLimit = (Number) subscription.get("max_ai_calls_per_month");
    result.put("platformDailyLimitReached", aiLimit != null && aiCallUsed >= aiLimit.longValue());
    result.put("platformResetAt", result.get("resetDate"));
    return result;
  }

  private Map<String, Object> activeSubscription() {
    String tenantCode = TenantContext.current();
    if (tenantCode == null || tenantCode.isBlank()) {
      throw error("MSG-30", "Tenant context is missing", HttpStatus.FORBIDDEN);
    }
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select sp.package_name,sp.max_ai_calls_per_month,sp.storage_limit_gb,"
                + "ts.end_date from public.tenants t"
                + " join public.tenant_subscriptions ts on ts.tenant_id=t.id"
                + " join public.service_packages sp on sp.id=ts.package_id"
                + " where t.code=? and ts.status='ACTIVE' and current_date between"
                + " ts.start_date and ts.end_date order by ts.end_date desc limit 1",
            tenantCode);
    if (rows.isEmpty()) {
      throw error(
          "MSG-83", "Tenant chưa có gói dịch vụ đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    return rows.getFirst();
  }

  public Map<String, Object> chunksPage(
      long id, long actor, int page, int size, boolean flaggedOnly) {
    document(id, actor);
    validatePage(page, size);
    String where = flaggedOnly ? " and flagged=true" : "";
    Long total =
        jdbc.queryForObject(
            "select count(*) from knowledge_chunks where document_id=?" + where, Long.class, id);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select chunk_index+1 as seq,null as position,null as page,content,flagged"
                + " from knowledge_chunks where document_id=?"
                + where
                + " order by chunk_index limit ? offset ?",
            id,
            size,
            page * size);
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("seq,asc")
            .build());
  }

  private List<Map<String, Object>> retrieve(String question, long actor) {
    List<Double> vector = embed(question);
    String scope = "USER:" + actor;
    return jdbc.query(
        "select d.id document_id,d.title,d.file_name,c.chunk_index,c.content from knowledge_chunks"
            + " c join knowledge_documents d on d.id=c.document_id where d.status='INDEXED' and"
            + " (d.scope='ALL' or d.scope=?) order by c.embedding <=> ?::vector limit 5",
        (rs, i) ->
            Map.of(
                "documentId",
                rs.getLong("document_id"),
                "title",
                rs.getString("title"),
                "fileName",
                rs.getString("file_name"),
                "chunkIndex",
                rs.getInt("chunk_index"),
                "content",
                rs.getString("content")),
        scope,
        vectorLiteral(vector));
  }

  private Map<String, Object> message(
      long id, String sender, String content, List<Map<String, Object>> sources) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", id);
    result.put("senderType", sender);
    result.put("content", content);
    result.put("sources", sources);
    result.put("functionCalled", null);
    result.put("rating", null);
    result.put("answerKind", sender.equals("ASSISTANT") ? "DOCUMENT" : "QUESTION");
    result.put("messageCode", null);
    result.put("ticketRefs", List.of());
    result.put("replyToMessageId", null);
    result.put("createdAt", java.time.Instant.now().toString());
    return result;
  }

  private String scopeType(String scope) {
    return scope.equals("ALL") ? "ALL" : scope.startsWith("USER:") ? "USER" : "ALL";
  }

  private void validatePage(int page, int size) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
  }

  private Object[] append(List<Object> args, Object... tail) {
    List<Object> values = new ArrayList<>(args);
    Collections.addAll(values, tail);
    return values.toArray();
  }

  private Map<String, Object> quota(long actor) {
    String tenantCode = TenantContext.current();
    if (tenantCode == null || tenantCode.isBlank()) {
      throw error("MSG-30", "Tenant context is missing", HttpStatus.FORBIDDEN);
    }
    List<Map<String, Object>> subscriptions =
        jdbc.queryForList(
            "select sp.package_name,sp.max_ai_calls_per_month,sp.storage_limit_gb,"
                + "ts.end_date from public.tenants t"
                + " join public.tenant_subscriptions ts on ts.tenant_id=t.id"
                + " join public.service_packages sp on sp.id=ts.package_id"
                + " where t.code=? and ts.status='ACTIVE' and current_date between"
                + " ts.start_date and ts.end_date order by ts.end_date desc limit 1",
            tenantCode);
    if (subscriptions.isEmpty()) {
      throw error(
          "MSG-83", "Tenant chưa có gói dịch vụ đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    Map<String, Object> subscription = subscriptions.getFirst();
    Long calls =
        jdbc.queryForObject(
            "select count(*) from chat_messages m join chat_sessions s on s.id=m.session_id where"
                + " m.role='USER' and date_trunc('month',m.created_at)=date_trunc('month',now())",
            Long.class);
    Long storage =
        jdbc.queryForObject(
            "select coalesce(sum(file_size),0) from knowledge_documents", Long.class);
    Long processing =
        jdbc.queryForObject(
            "select count(*) from knowledge_documents where status='PENDING'", Long.class);
    Long usable =
        jdbc.queryForObject(
            "select count(*) from knowledge_documents where status='INDEXED'", Long.class);
    Number aiLimit = (Number) subscription.get("max_ai_calls_per_month");
    Number storageLimit = (Number) subscription.get("storage_limit_gb");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("keyMode", currentEncryptedKey() == null ? "PLATFORM_KEY" : "TENANT_KEY");
    result.put("packageName", subscription.get("package_name"));
    result.put("used", calls == null ? 0 : calls);
    result.put("limit", aiLimit);
    result.put("resetDate", java.time.YearMonth.now().plusMonths(1).atDay(1).toString());
    result.put(
        "dailyLimitReached", aiLimit != null && calls != null && calls >= aiLimit.longValue());
    result.put("dailyResetAt", null);
    result.put("processingDocuments", processing == null ? 0 : processing);
    result.put("usableDocuments", usable == null ? 0 : usable);
    result.put("storageBytesUsed", storage == null ? 0 : storage);
    result.put(
        "storageBytesLimit",
        storageLimit == null ? null : storageLimit.longValue() * 1024 * 1024 * 1024);
    return result;
  }

  private void ensureAiCallAvailable() {
    Map<String, Object> current = quota(0);
    Object limit = current.get("limit");
    Object used = current.get("used");
    if (limit instanceof Number max
        && used instanceof Number consumed
        && consumed.longValue() >= max.longValue()) {
      throw error(
          "MSG-34", "Tenant đã vượt hạn mức gọi AI trong tháng", HttpStatus.TOO_MANY_REQUESTS);
    }
  }

  private void ensureStorageAvailable(long incomingBytes) {
    Map<String, Object> current = quota(0);
    Object limit = current.get("storageBytesLimit");
    Object used = current.get("storageBytesUsed");
    if (limit instanceof Number max
        && used instanceof Number consumed
        && consumed.longValue() + incomingBytes > max.longValue()) {
      throw error(
          "MSG-34",
          "Dung lượng lưu trữ của tenant đã đạt hạn mức",
          HttpStatus.INSUFFICIENT_STORAGE);
    }
  }

  private List<Double> embedWithKey(String text, String key) {
    Map<String, Object> body = Map.of("content", Map.of("parts", List.of(Map.of("text", text))));
    return embedding(pathForEmbedding(), body, key);
  }

  private List<Double> embed(String text) {
    Map<String, Object> body = Map.of("content", Map.of("parts", List.of(Map.of("text", text))));
    return embedding(pathForEmbedding(), body, apiKey());
  }

  private String pathForEmbedding() {
    return "models/text-embedding-004:embedContent";
  }

  private List<Double> embedding(String path, Map<String, Object> body, String key) {
    if (key == null || key.isBlank()) {
      throw error("MSG-83", "Chưa cấu hình Gemini API key", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    Map<?, ?> response = gemini(path, body, key);
    Object emb = response.get("embedding");
    if (!(emb instanceof Map<?, ?> map) || !(map.get("values") instanceof List<?> values))
      throw error("MSG-83", "Gemini không trả vector", HttpStatus.BAD_GATEWAY);
    List<Double> result = new ArrayList<>();
    for (Object v : values) result.add(((Number) v).doubleValue());
    if (result.size() != 768)
      throw error("MSG-83", "Vector Gemini không đúng 768 chiều", HttpStatus.BAD_GATEWAY);
    return result;
  }

  private GeneratedAnswer generate(long session, String question, List<String> context) {
    Map<String, Object> cfg = configInternal();
    List<Map<String, Object>> contents = new ArrayList<>();
    for (Map<String, Object> m :
        jdbc.queryForList(
            "select role,content from chat_messages where session_id=? order by id desc limit 12",
            session))
      contents.add(
          Map.of(
              "role",
              "USER".equals(m.get("role")) ? "user" : "model",
              "parts",
              List.of(Map.of("text", m.get("content")))));
    Collections.reverse(contents);
    String corpus = String.join("\n\n---\n\n", context);
    contents.add(
        Map.of(
            "role",
            "user",
            "parts",
            List.of(
                Map.of(
                    "text",
                    "Question:\n" + question + "\n\nTenant knowledge context:\n" + corpus))));
    Map<String, Object> body = new LinkedHashMap<>();
    body.put(
        "systemInstruction",
        Map.of(
            "parts",
            List.of(
                Map.of(
                    "text", Objects.toString(cfg.get("system_prompt"), "Answer in Vietnamese.")))));
    body.put("contents", contents);
    body.put(
        "generationConfig",
        Map.of(
            "temperature",
            ((Number) cfg.get("temperature")).doubleValue(),
            "maxOutputTokens",
            ((Number) cfg.get("max_tokens")).intValue()));
    Map<?, ?> response = gemini("models/" + cfg.get("model_name") + ":generateContent", body);
    try {
      List<?> candidates = (List<?>) response.get("candidates");
      Map<?, ?> c = (Map<?, ?>) candidates.getFirst();
      Map<?, ?> content = (Map<?, ?>) c.get("content");
      List<?> parts = (List<?>) content.get("parts");
      String text = Objects.toString(((Map<?, ?>) parts.getFirst()).get("text"), "");
      int tokens =
          response.get("usageMetadata") instanceof Map<?, ?> usage
                  && usage.get("totalTokenCount") instanceof Number total
              ? total.intValue()
              : 0;
      return new GeneratedAnswer(text, tokens);
    } catch (Exception ex) {
      throw error("MSG-83", "Gemini trả về phản hồi không hợp lệ", HttpStatus.BAD_GATEWAY);
    }
  }

  private record GeneratedAnswer(String text, int totalTokens) {}

  private Map<String, Object> configInternal() {
    List<Map<String, Object>> r =
        jdbc.queryForList(
            "select api_key_encrypted,model_name,system_prompt,temperature,max_tokens from"
                + " assistant_configs where id=1");
    if (r.isEmpty()) throw error("MSG-83", "Chưa cấu hình Gemini", HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> c = r.getFirst();
    if (c.get("api_key_encrypted") == null)
      throw error("MSG-83", "Chưa cấu hình Gemini API key", HttpStatus.UNPROCESSABLE_ENTITY);
    c.put("api_key_encrypted", decrypt((String) c.get("api_key_encrypted")));
    return c;
  }

  private Map<?, ?> gemini(String path, Object body) {
    return gemini(path, body, apiKey());
  }

  private Map<?, ?> gemini(String path, Object body, String key) {
    if (key == null || key.isBlank()) {
      throw error("MSG-83", "Chưa cấu hình Gemini API key", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    try {
      Map<?, ?> r =
          http.post()
              .uri("https://generativelanguage.googleapis.com/v1beta/" + path)
              .header("x-goog-api-key", key)
              .body(body)
              .retrieve()
              .body(Map.class);
      if (r == null) throw new IllegalStateException("Empty Gemini response");
      return r;
    } catch (Exception e) {
      throw error("MSG-83", "Không thể gọi Gemini API", HttpStatus.BAD_GATEWAY);
    }
  }

  private String apiKey() {
    return (String) configInternal().get("api_key_encrypted");
  }

  private String currentEncryptedKey() {
    List<String> r =
        jdbc.query(
            "select api_key_encrypted from assistant_configs where id=1",
            (rs, i) -> rs.getString(1));
    return r.isEmpty() ? null : r.getFirst();
  }

  private String extract(byte[] bytes, String filename) {
    String lower = filename.toLowerCase(Locale.ROOT);
    if (!(lower.endsWith(".txt")
        || lower.endsWith(".md")
        || lower.endsWith(".csv")
        || lower.endsWith(".log")
        || lower.endsWith(".pdf")
        || lower.endsWith(".docx")
        || lower.endsWith(".xlsx")))
      throw error(
          "MSG-58", "Chỉ hỗ trợ TXT, MD, CSV, LOG, PDF, DOCX và XLSX", HttpStatus.BAD_REQUEST);
    String text;
    try {
      if (lower.endsWith(".txt")
          || lower.endsWith(".md")
          || lower.endsWith(".csv")
          || lower.endsWith(".log")) {
        text = new String(bytes, StandardCharsets.UTF_8);
      } else {
        BodyContentHandler handler = new BodyContentHandler(-1);
        Metadata metadata = new Metadata();
        metadata.set("resourceName", filename);
        new AutoDetectParser()
            .parse(new ByteArrayInputStream(bytes), handler, metadata, new ParseContext());
        text = handler.toString();
      }
    } catch (Exception ex) {
      throw error("MSG-58", "Không thể đọc nội dung tệp", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    text = text.replace("\u0000", "").trim();
    if (text.isBlank())
      throw error("MSG-58", "Tệp không có nội dung văn bản", HttpStatus.UNPROCESSABLE_ENTITY);
    return text;
  }

  private List<String> chunks(String text) {
    List<String> out = new ArrayList<>();
    int pos = 0;
    while (pos < text.length()) {
      int end = Math.min(pos + 1200, text.length());
      if (end < text.length()) {
        int cut = text.lastIndexOf('\n', end);
        if (cut > pos + 600) end = cut;
      }
      out.add(text.substring(pos, end).trim());
      pos = end < text.length() ? Math.max(pos + 1, end - 120) : end;
    }
    return out;
  }

  private String vectorLiteral(List<Double> vector) {
    StringJoiner j = new StringJoiner(",", "[", "]");
    for (double v : vector) j.add(Double.toString(v));
    return j.toString();
  }

  private void validateFile(MultipartFile f) {
    if (f == null || f.isEmpty() || f.getSize() > MAX_FILE_BYTES)
      throw error("MSG-58", "Tệp trống hoặc vượt 20 MiB", HttpStatus.BAD_REQUEST);
    extractName(f);
  }

  private void extractName(MultipartFile f) {
    String name = f.getOriginalFilename();
    if (name == null || name.contains("/") || name.contains("\\"))
      throw error("MSG-58", "Tên tệp không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!(name.toLowerCase(Locale.ROOT).endsWith(".txt")
        || name.toLowerCase(Locale.ROOT).endsWith(".md")
        || name.toLowerCase(Locale.ROOT).endsWith(".csv")
        || name.toLowerCase(Locale.ROOT).endsWith(".log")
        || name.toLowerCase(Locale.ROOT).endsWith(".pdf")
        || name.toLowerCase(Locale.ROOT).endsWith(".docx")
        || name.toLowerCase(Locale.ROOT).endsWith(".xlsx")))
      throw error(
          "MSG-58", "Chỉ nhận TXT, MD, CSV, LOG, PDF, DOCX và XLSX", HttpStatus.BAD_REQUEST);
  }

  private Map<String, Object> session(long id, long actor) {
    List<Map<String, Object>> r =
        jdbc.queryForList(
            "select id,title,user_id from chat_sessions where id=? and user_id=?", id, actor);
    if (r.isEmpty()) throw error("MSG-32", "Không tìm thấy phiên hỏi đáp", HttpStatus.NOT_FOUND);
    return r.getFirst();
  }

  private boolean hasPermission(long user, String permission) {
    Integer n =
        jdbc.queryForObject(
            "select count(*) from user_roles ur join role_permissions rp on rp.role_id=ur.role_id"
                + " where ur.user_id=? and rp.permission_code=?",
            Integer.class,
            user,
            permission);
    return n != null && n > 0;
  }

  private void require(long user, String permission) {
    if (!hasPermission(user, permission))
      throw error("MSG-30", "Thiếu quyền " + permission, HttpStatus.FORBIDDEN);
  }

  private Map<String, Object> one(String sql, Object... args) {
    List<Map<String, Object>> r = jdbc.queryForList(sql, args);
    if (r.isEmpty()) throw error("MSG-32", "Không tìm thấy tài liệu", HttpStatus.NOT_FOUND);
    return r.getFirst();
  }

  private String encrypt(String plain) {
    try {
      byte[] iv = new byte[12];
      new SecureRandom().nextBytes(iv);
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(128, iv));
      byte[] encrypted = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
      byte[] packed = new byte[iv.length + encrypted.length];
      System.arraycopy(iv, 0, packed, 0, iv.length);
      System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
      return Base64.getEncoder().encodeToString(packed);
    } catch (Exception e) {
      throw error("MSG-59", "Không mã hóa được API key", HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  private String decrypt(String packed) {
    try {
      byte[] raw = Base64.getDecoder().decode(packed);
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(128, Arrays.copyOf(raw, 12)));
      return new String(c.doFinal(Arrays.copyOfRange(raw, 12, raw.length)), StandardCharsets.UTF_8);
    } catch (Exception e) {
      throw error("MSG-59", "Không giải mã được API key", HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  private String safeMessage(Exception e) {
    return e instanceof BusinessException
        ? e.getMessage()
        : "Indexing failed; check Gemini configuration and file encoding";
  }

  private BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
  }
}
