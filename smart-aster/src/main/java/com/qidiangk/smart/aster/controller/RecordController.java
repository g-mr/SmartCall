package com.qidiangk.smart.aster.controller;

import com.qidiangk.smart.aster.service.ICallInfoService;
import com.qidiangk.smart.resource.api.feign.FileClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import top.jpower.core.boot.controller.BaseController;
import top.jpower.core.util.rsp.R;

@Slf4j
@Tag(name = "录音接口")
@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/record")
public class RecordController extends BaseController {

    private final FileClient fileClient;
    private final ICallInfoService callInfoService;

    @SneakyThrows
    @Operation(summary = "录音回传", description = "Asterisk 录音结束后通过 curl 推送完整录音，上传外部存储并回写文件ID")
    @PostMapping(value = "upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Void> upload(@NotBlank(message = "录音ID不能为空") @Parameter(description = "录音ID") @RequestParam(value = "recordId",required = true) String recordId,
                          @Parameter(description = "录音文件") @RequestPart("file") MultipartFile file) {
        R<Long> r = fileClient.uploadByte(file.getBytes(), file.getOriginalFilename());
        if (!r.isStatus()) {
            return R.fail(r.getMessage());
        }
        callInfoService.saveFile(r.getData(), recordId);
        return R.ok();
    }

}
