package com.comp4348.store.paymentdispatch;
import com.comp4348.store.config.MessagingTopologyInitializer;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
class MessagingTopologyInitializerTest {
    @Test void declaresQueuesBeforeAnyPublisherAndDoesNotRepeatAfterSuccess() {
        var admin=mock(RabbitAdmin.class); var topology=new MessagingTopologyInitializer(admin);
        topology.initialize(); topology.initialize(); verify(admin,times(1)).initialize();
    }
    @Test void brokerOutageIsRetriedAndDoesNotFailTheApplication() {
        var admin=mock(RabbitAdmin.class);
        doThrow(new IllegalStateException("Broker down")).doNothing().when(admin).initialize();
        var topology=new MessagingTopologyInitializer(admin);
        topology.initialize(); topology.initialize(); verify(admin,times(2)).initialize();
    }
}
