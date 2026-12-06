package com.chmsts.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** 分割登记表单：按部位批量登记，合计不得超过胴体重量 */
@Getter
@Setter
@NoArgsConstructor
public class MeatSplitForm {

    private Long slaughterRecordId;

    private List<MeatSplitRow> rows = new ArrayList<>();
}
