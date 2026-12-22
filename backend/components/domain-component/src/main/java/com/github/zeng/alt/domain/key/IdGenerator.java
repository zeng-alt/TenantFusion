package com.github.zeng.alt.domain.key;

import java.time.Clock;

/**
 * Sonyflake is a distributed unique ID generator inspired by Twitter's Snowflake. <br/>
 *
 *   - 39 bits for time in units of 10 msec<br/>
 *   -  8 bits for a sequence number<br/>
 *   - 16 bits for a machine id<br/>
 *
 * 时钟回拨或序号耗尽时，按 waitForNextTimeBitSlotIfUnusual 决定是否允许等待。
 *
 * @author Horse Luke
 *
 */
public class IdGenerator {

    private final Clock clock;
    private final long startTimestampIn10ms;
    private final int machineBits;
    private final long machineId;
    private final long maxSequence;
    private final boolean waitForNextSlot;

    private long currentSlot = -1;
    private long sequence;

    public IdGenerator() {
        this(new IdGeneratorProperties());
    }

    public IdGenerator(IdGeneratorProperties properties) {
        this(properties, Clock.systemUTC());
    }

    IdGenerator(IdGeneratorProperties properties, Clock clock) {
        properties.validate();
        this.clock = clock;
        startTimestampIn10ms = properties.getStartTimestampIn10ms();
        machineBits = properties.getLengthMachineIdBit();
        machineId = properties.getMachineId();
        maxSequence = properties.getMaxNumberSequenceBit();
        waitForNextSlot = properties.getWaitForNextTimeBitSlotIfUnusual();
    }

    /** 时间回拨时沿用上一时间片的剩余序号，序号用尽后才等待。 */
    public synchronized long nextId() {
        final long slot = timeSlot();
        if (slot > currentSlot) {
            currentSlot = slot;
            sequence = 0;
        } else if (slot < currentSlot && !waitForNextSlot) {
            throw new IllegalStateException("CAN_NOT_GENERATE_NEXT_ID_BY_CLOCK_BACKWARD");
        } else if (sequence < maxSequence) {
            sequence++;
        } else {
            currentSlot = awaitNextSlot();
            sequence = 0;
        }
        return (currentSlot << IdGeneratorProperties.LENGTH_OTHER_BIT_SLOT) | (sequence << machineBits) | machineId;
    }

    private long timeSlot() {
        final long slot = clock.millis() / 10 - startTimestampIn10ms;
        if (slot > IdGeneratorProperties.MAX_NUMBER_TIME_BIT_SLOT) {
            throw new IllegalStateException("TIME_BIT_SLOT_NUMBER_REACH_MAX");
        }
        if (slot < 0 && currentSlot < 0) {
            throw new IllegalStateException("CAN_NOT_GENERATE_NEXT_ID_BY_CLOCK_BACKWARD");
        }
        return slot;
    }

    private long awaitNextSlot() {
        if (!waitForNextSlot) {
            throw new IllegalStateException("CAN_NOT_GENERATE_NEXT_ID_BY_SEQUENCE_FULL");
        }
        long slot;
        do {
            try {
                Thread.sleep(10);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("等待下一时间片时被中断", interrupted);
            }
            slot = timeSlot();
        } while (slot <= currentSlot);
        return slot;
    }
}
