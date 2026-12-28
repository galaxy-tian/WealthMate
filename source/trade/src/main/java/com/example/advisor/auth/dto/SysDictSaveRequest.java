package com.example.advisor.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SysDictSaveRequest {

    @NotBlank(message = "dictType cannot be blank")
    private String dictType;

    @NotBlank(message = "dictLabel cannot be blank")
    private String dictLabel;

    @NotBlank(message = "dictValue cannot be blank")
    private String dictValue;

    private Integer sortNo;
    private Integer status;
    private String remark;
}
