package com.recrutement.controller;

import com.recrutement.service.*;
import com.recrutement.entity.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.PathResource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController @RequestMapping("/api/chat") @RequiredArgsConstructor
public class ChatController {
    private final ChatService chat;
    private final DocumentStorageService storage;
    @GetMapping("/conversations")
    public List<ChatService.ConversationView> list(@AuthenticationPrincipal User u) { return chat.list(u); }
    @PostMapping("/conversations")
    public ChatService.ConversationView create(@AuthenticationPrincipal User u, @Valid @RequestBody ChatService.Create r) { return chat.create(u,r); }
    @PatchMapping("/conversations/{id}")
    public ChatService.ConversationView rename(@AuthenticationPrincipal User u, @PathVariable Long id, @Valid @RequestBody ChatService.Rename r) { return chat.rename(u,id,r); }
    @DeleteMapping("/conversations/{id}")
    public void delete(@AuthenticationPrincipal User u, @PathVariable Long id) { chat.delete(u,id); }
    @GetMapping("/conversations/{id}/messages")
    public List<ChatService.MessageView> messages(@AuthenticationPrincipal User u, @PathVariable Long id) { return chat.history(u,id); }
    @PostMapping("/conversations/{id}/messages")
    public ChatService.MessageView ask(@AuthenticationPrincipal User u, @PathVariable Long id, @Valid @RequestBody ChatService.Ask r) { return chat.ask(u,id,r); }
    @GetMapping("/documents/{id}/file")
    public ResponseEntity<PathResource> file(@AuthenticationPrincipal User u, @PathVariable Long id) {
        var d = chat.document(u,id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.getName(), StandardCharsets.UTF_8).build().toString())
            .body(new PathResource(storage.resolve(d.getFilePath())));
    }
}

