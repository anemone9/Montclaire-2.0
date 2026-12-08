package com.comp4348.deliveryco.domain;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
public class DeliveryJob {
    @Id private Long orderId;
    @Column(columnDefinition="text",nullable=false) private String requestJson;
    @Version private long version;
    private int nextStage;
    private int lostStage;
    private Instant nextStageAt;
    private boolean finished;
    protected DeliveryJob() { }
    public DeliveryJob(Long id,String json,int lostStage) { orderId=id; requestJson=json; this.lostStage=lostStage; nextStageAt=Instant.now(); }
    public Long getOrderId() { return orderId; }
    public String getRequestJson() { return requestJson; }
    public int getNextStage() { return nextStage; }
    public int getLostStage() { return lostStage; }
    public Instant getNextStageAt() { return nextStageAt; }
    public boolean isFinished() { return finished; }
    public void advance(long seconds) { if(nextStage==lostStage || nextStage==3) finished=true; else { nextStage++; nextStageAt=Instant.now().plusSeconds(seconds); } }
}
