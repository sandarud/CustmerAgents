/*
 *  Copyright (c) 2019 Entgra (pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 *  Entgra (pvt) Ltd. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

 // IEnrollmentService.aidl
package io.entgra.iot.agent.api;

import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;

/**
 * IEnrollmentService provides interface to enroll agent application with Entgra IoT Server. This
 * service can only execute from application which use same signing signature as the Entgra IoT
 * agent. In order to access this AIDL interface, 3rd party applications must declare use of below
 * permission in their manifests.
 *      io.entgra.iot.agent.permission.ACCESS
 * External applications can start and bind with service using below action
 *      io.entgra.iot.agent.enrollment.START_SERVICE
 */
interface IEnrollmentService {

    /**
     * Enroll agent using mutual SSL. Required certificates must be exists at android keystore or
     * keystore.bks and truststore.bks in iDPProxy/src/main/raw/ directoy of the project.
     *
     * @param gatewayHost       - Url of the IoT Server gateway. Ex: http://192.168.8.150:8280
     * @param enrollmentType    - Enrollment type of the agent. (BYOD, COPE, COSU) Ex: BYOD
     * @param licenseCallback   - Optional callback to receive license text to accept.
     *                            If this is not null, acceptLicense() method of this service should
     *                            call in order to proceed with licese acceptance.
     * @param resultCallback    - Callback to receive status of the enrollment. onSuccess() will call
     *                            upoun successful enrollment, onError() will call upoun any failures.
     */
    void enrollWithCert(String gatewayHost, String enrollmentType, ILicenseCallback licenseCallback,
        IResultCallback resultCallback);

    /**
     * Enroll agent using specified credentials.
     *
     * @param gatewayHost       - Url of the IoT Server gateway. Ex: http://192.168.8.150:8280
     * @param enrollmentType    - Enrollment type of the agent. (BYOD, COPE, COSU) Ex: BYOD
     * @param tenantDomain      - Tenant domain of the user
     * @param username          - User name of the user without tenant domain
     * @param password          - Password of the user
     * @param licenseCallback   - Optional callback to receive license text to accept.
     *                            If this is not null, acceptLicense() method of this service should
     *                            call in order to proceed with licese acceptance.
     * @param resultCallback    - Callback to receive status of the enrollment. onSuccess() will call
     *                            upoun successful enrollment, onError() will call upoun any failures.
     */
    void enrollWithCredentials(String gatewayHost, String enrollmentType, String tenantDomain, String username,
        String password, ILicenseCallback licenseCallback, IResultCallback resultCallback);

    /**
     * Enroll agent using mutual SSL. Required certificates must be exists at android keystore or
     * keystore.bks and truststore.bks in iDPProxy/src/main/raw/ directoy of the project.
     *
     * @param gatewayHost       - Url of the IoT Server gateway. Ex: http://192.168.8.150:8280
     * @param enrollmentType    - Enrollment type of the agent. (BYOD, COPE, COSU) Ex: BYOD
     * @param adminToken        - Admin token issued for enroll the deivce.
     * @param licenseCallback   - Optional callback to receive license text to accept.
     *                            If this is not null, acceptLicense() method of this service should
     *                            call in order to proceed with licese acceptance.
     * @param resultCallback    - Callback to receive status of the enrollment. onSuccess() will call
     *                            upoun successful enrollment, onError() will call upoun any failures.
     */
    void enrollWithToken(String gatewayHost, String enrollmentType, String adminToken, ILicenseCallback licenseCallback,
        IResultCallback resultCallback);

    /**
     * Re-authenticate agent upoun authentication failure
     *
     * @param username          - User name of the user without tenant domain
     * @param password          - Password of the user
     * @param resultCallback    - Callback to receive status of the reauthentication. onSuccess() will
     *                            call upoun successful enrollment, onError() will call upoun any
     *                            failures.
     */
    void reauthenticate(String username, String password, IResultCallback resultCallback);

    /**
     * Un enroll the agent from IoT Server
     *
     * @param resultCallback    - Callback to receive status of the unenrollment. onSuccess() will
     *                            call upoun successful unenrollment, onError() will call upoun any
     *                            failures.
     */
    void unenroll(IResultCallback resultCallback);

    /**
     * Checks enrollment status of the agent.
     *
     * @param resultCallback    - Callback to receive status of the enrollment. onSuccess() will
     *                            call upoun successful enrollment check. Additional data message
     *                            will state the current enrollment status. onError() will call
     *                            upoun any failures.
     */
    void enrollmentStatus(IResultCallback resultCallback);

    /**
     * Sets the pin code to prevent unauthorized wipes.
     *
     * @param pinCode           - 4 digit numeric pin
     */
    void setPinCode(int pinCode);

    /**
     * Continue enrollement with license acceptance.
     *
     * @param isAccepted        - true: accepts the license, false: rejects the license
     */
    void acceptLicense(boolean isAccepted);
}
