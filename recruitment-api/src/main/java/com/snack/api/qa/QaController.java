package com.snack.api.qa;

import com.snack.common.api.ApiResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/qa")
public class QaController {

    private final QaService qaService;

    public QaController(QaService qaService) {
        this.qaService = qaService;
    }

    @PostMapping("/ask")
    public ApiResult<QaDtos.QaResponse> ask(@RequestBody QaDtos.QaRequest request) {
        return ApiResult.ok(qaService.ask(request));
    }
}
