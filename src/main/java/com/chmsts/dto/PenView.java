package com.chmsts.dto;

import com.chmsts.entity.Cattle;
import com.chmsts.entity.Pen;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** 栏舍视图：容量、占用与在栏牛只 */
@Getter
@Setter
@NoArgsConstructor
public class PenView {

    private Pen pen;
    private long occupancy;
    private List<Cattle> cattle = new ArrayList<>();

    public int getCapacity() {
        return pen == null || pen.getCapacity() == null ? 0 : pen.getCapacity();
    }

    public long getVacancy() {
        return Math.max(0, getCapacity() - occupancy);
    }

    public double getUsagePercent() {
        return getCapacity() <= 0 ? 0 : Math.round(occupancy * 1000.0 / getCapacity()) / 10.0;
    }

    public boolean isFull() {
        return occupancy >= getCapacity();
    }
}
