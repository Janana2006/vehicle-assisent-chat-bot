package com.ai.boat.controller;

import com.ai.boat.service.AssistantService;

import com.ai.boat.dto.AssistantDtos.*;
import com.ai.boat.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AI maintenance assistant (login required so conversations are saved). */
@RestController
@RequestMapping("/api/assistant/sessions")
public class AssistantController {

    private final AssistantService service;

    public AssistantController(AssistantService service) {
        this.service = service;
    }

    @GetMapping
    public List<SessionSummary> list() {
        return service.list(CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse start(@Valid @RequestBody StartSessionRequest req) {
        return service.start(CurrentUser.id(), req);
    }

    @GetMapping("/{id}")
    public SessionResponse get(@PathVariable Long id) {
        return service.get(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/messages")
    public ExchangeResponse send(@PathVariable Long id, @Valid @RequestBody SendMessageRequest req) {
        return service.send(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(CurrentUser.id(), id);
    }
}
