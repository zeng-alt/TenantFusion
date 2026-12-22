package com.github.zeng.alt.domain.key;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 位宽和机器号在 Spring 完成绑定后统一校验，避免依赖属性绑定顺序。 */
@Getter
@Setter
@NoArgsConstructor
@ConfigurationProperties(prefix = "id")
public class IdGeneratorProperties {

    public static final int LENGTH_TIME_BIT_SLOT = 39;
    public static final long MAX_NUMBER_TIME_BIT_SLOT = (1L << LENGTH_TIME_BIT_SLOT) - 1;
    public static final int LENGTH_OTHER_BIT_SLOT = 24;

    private int lengthSequenceBit = 8;
    private int lengthMachineIdBit = 16;
    // 历史起点以 10ms 为单位，不能按 Unix 秒重新换算。
    private long startTimestampIn10ms = 1409529600L;
    private long machineId;
    private boolean waitForNextTimeBitSlotIfUnusual = true;

    public IdGeneratorProperties(int lengthSequenceBit, int lengthMachineIdBit) {
        this.lengthSequenceBit = lengthSequenceBit;
        this.lengthMachineIdBit = lengthMachineIdBit;
        validate();
    }

    void validate() {
        if (lengthSequenceBit <= 0 || lengthMachineIdBit <= 0
                || lengthSequenceBit + lengthMachineIdBit != LENGTH_OTHER_BIT_SLOT) {
            throw new IllegalArgumentException("序列号和机器号的位数必须为正，合计为 24");
        }
        if (machineId < 0 || machineId > getMaxNumberMachineIdBit()) {
            throw new IllegalArgumentException("机器号必须在 0 到 " + getMaxNumberMachineIdBit() + " 之间");
        }
    }

    public long getMaxNumberSequenceBit() {
        return (1L << lengthSequenceBit) - 1;
    }

    public long getMaxNumberMachineIdBit() {
        return (1L << lengthMachineIdBit) - 1;
    }

    public void setStartTimestampByMilsec(long millis) {
        startTimestampIn10ms = millis / 10;
    }

    public void setStartTimestampByUnixTimestamp(long seconds) {
        startTimestampIn10ms = seconds * 100;
    }

    public boolean getWaitForNextTimeBitSlotIfUnusual() {
        return waitForNextTimeBitSlotIfUnusual;
    }
}
