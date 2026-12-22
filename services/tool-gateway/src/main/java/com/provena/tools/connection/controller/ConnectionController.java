package com.provena.tools.connection.controller;

import com.provena.platform.security.Caller;
import com.provena.spec.ToolDescription;
import com.provena.tools.connection.model.ConnectionView;
import com.provena.tools.connection.model.ImportRequest;
import com.provena.tools.connection.model.NewConnection;
import com.provena.tools.connection.service.ConnectAppService;
import com.provena.tools.connection.service.ImportToolsService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets admins connect business apps. */
@RestController
@RequestMapping("/v1/connections")
public class ConnectionController {

  private final ConnectAppService connectAppService;
  private final ImportToolsService importToolsService;

  public ConnectionController(
      ConnectAppService connectAppService, ImportToolsService importToolsService) {
    this.connectAppService = connectAppService;
    this.importToolsService = importToolsService;
  }

  @GetMapping
  public List<ConnectionView> list(Caller caller) {
    return connectAppService.list(caller.tenantId());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ConnectionView connect(Caller caller, @Valid @RequestBody NewConnection request) {
    return connectAppService.connect(caller, request);
  }

  @PostMapping("/{connectionId}/import")
  public List<ToolDescription> importTools(
      Caller caller, @PathVariable UUID connectionId, @RequestBody ImportRequest request) {
    return importToolsService.importTools(caller, connectionId, request);
  }

  @DeleteMapping("/{connectionId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void disconnect(Caller caller, @PathVariable UUID connectionId) {
    connectAppService.disconnect(caller, connectionId);
  }
}
