package org.wso2.iot.agent.services.shell;

import android.content.Context;

import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import static com.google.common.truth.Truth.assertThat;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.DeviceInfoPayload;
import org.wso2.iot.agent.utils.Constants;

@RunWith(AndroidJUnit4ClassRunner.class)
public class DeviceInfoPayloadTest {
    Context context;


    @Before
    public void setup(){
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    private Operation getTestOperation(){
        Operation operation = new Operation();
        operation.setCode(Constants.Operation.DEVICE_INFO);
        return operation;
    }

    @Test
    public void stage01_getDeviceInfoPayloadNotNull() throws AndroidAgentException {
        DeviceInfoPayload deviceInfoPayload = new DeviceInfoPayload(context);
        deviceInfoPayload.build("BYOD","admin");
        String replyPayload = deviceInfoPayload.getDeviceInfoPayload();
        assertThat(replyPayload).isNotNull();
    }


}
