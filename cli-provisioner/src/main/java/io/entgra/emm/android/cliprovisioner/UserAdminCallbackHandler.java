/*
 *  Copyright (c) 2019, Entgra (pvt) Ltd. (http://entgra.io)
 *
 *  All Rights Reserved.
 *
 *  Unauthorized copying of this file, via any medium is strictly prohibited.
 *  Proprietary and confidential.
 */

/**
 * UserAdminCallbackHandler.java
 * <p>
 * This file was auto-generated from WSDL
 * by the Apache Axis2 version: 1.7.9  Built on : Nov 16, 2018 (12:05:37 GMT)
 */
package io.entgra.emm.android.cliprovisioner;


/**
 *  UserAdminCallbackHandler Callback class, Users can extend this class and implement
 *  their own receiveResult and receiveError methods.
 */
public abstract class UserAdminCallbackHandler {
    protected Object clientData;

    /**
     * User can pass in any object that needs to be accessed once the NonBlocking
     * Web service call is finished and appropriate method of this CallBack is called.
     * @param clientData Object mechanism by which the user can pass in user data
     * that will be avilable at the time this callback is called.
     */
    public UserAdminCallbackHandler(Object clientData) {
        this.clientData = clientData;
    }

    /**
     * Please use this constructor if you don't want to set any clientData
     */
    public UserAdminCallbackHandler() {
        this.clientData = null;
    }

    /**
     * Get the client data
     */
    public Object getClientData() {
        return clientData;
    }

    /**
     * auto generated Axis2 call back method for changePasswordByUser method
     * override this method for handling normal response from changePasswordByUser operation
     */
    public void receiveResultchangePasswordByUser() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from changePasswordByUser operation
     */
    public void receiveErrorchangePasswordByUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for isSharedRolesEnabled method
     * override this method for handling normal response from isSharedRolesEnabled operation
     */
    public void receiveResultisSharedRolesEnabled(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.IsSharedRolesEnabledResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from isSharedRolesEnabled operation
     */
    public void receiveErrorisSharedRolesEnabled(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getUsersOfRole method
     * override this method for handling normal response from getUsersOfRole operation
     */
    public void receiveResultgetUsersOfRole(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetUsersOfRoleResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getUsersOfRole operation
     */
    public void receiveErrorgetUsersOfRole(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getAllPermittedRoleNames method
     * override this method for handling normal response from getAllPermittedRoleNames operation
     */
    public void receiveResultgetAllPermittedRoleNames(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetAllPermittedRoleNamesResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getAllPermittedRoleNames operation
     */
    public void receiveErrorgetAllPermittedRoleNames(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for addRemoveUsersOfRole method
     * override this method for handling normal response from addRemoveUsersOfRole operation
     */
    public void receiveResultaddRemoveUsersOfRole() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from addRemoveUsersOfRole operation
     */
    public void receiveErroraddRemoveUsersOfRole(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for addUser method
     * override this method for handling normal response from addUser operation
     */
    public void receiveResultaddUser() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from addUser operation
     */
    public void receiveErroraddUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for listAllUsers method
     * override this method for handling normal response from listAllUsers operation
     */
    public void receiveResultlistAllUsers(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.ListAllUsersResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from listAllUsers operation
     */
    public void receiveErrorlistAllUsers(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for listUserByClaim method
     * override this method for handling normal response from listUserByClaim operation
     */
    public void receiveResultlistUserByClaim(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.ListUserByClaimResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from listUserByClaim operation
     */
    public void receiveErrorlistUserByClaim(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getRolesOfUser method
     * override this method for handling normal response from getRolesOfUser operation
     */
    public void receiveResultgetRolesOfUser(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetRolesOfUserResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getRolesOfUser operation
     */
    public void receiveErrorgetRolesOfUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for updateUsersOfRole method
     * override this method for handling normal response from updateUsersOfRole operation
     */
    public void receiveResultupdateUsersOfRole() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from updateUsersOfRole operation
     */
    public void receiveErrorupdateUsersOfRole(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getRolesOfCurrentUser method
     * override this method for handling normal response from getRolesOfCurrentUser operation
     */
    public void receiveResultgetRolesOfCurrentUser(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetRolesOfCurrentUserResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getRolesOfCurrentUser operation
     */
    public void receiveErrorgetRolesOfCurrentUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for listUserByClaimWithPermission method
     * override this method for handling normal response from listUserByClaimWithPermission operation
     */
    public void receiveResultlistUserByClaimWithPermission(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.ListUserByClaimWithPermissionResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from listUserByClaimWithPermission operation
     */
    public void receiveErrorlistUserByClaimWithPermission(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for deleteRole method
     * override this method for handling normal response from deleteRole operation
     */
    public void receiveResultdeleteRole() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from deleteRole operation
     */
    public void receiveErrordeleteRole(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for changePassword method
     * override this method for handling normal response from changePassword operation
     */
    public void receiveResultchangePassword() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from changePassword operation
     */
    public void receiveErrorchangePassword(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for addRemoveRolesOfUser method
     * override this method for handling normal response from addRemoveRolesOfUser operation
     */
    public void receiveResultaddRemoveRolesOfUser() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from addRemoveRolesOfUser operation
     */
    public void receiveErroraddRemoveRolesOfUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for addInternalRole method
     * override this method for handling normal response from addInternalRole operation
     */
    public void receiveResultaddInternalRole() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from addInternalRole operation
     */
    public void receiveErroraddInternalRole(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for updateRolesOfUser method
     * override this method for handling normal response from updateRolesOfUser operation
     */
    public void receiveResultupdateRolesOfUser() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from updateRolesOfUser operation
     */
    public void receiveErrorupdateRolesOfUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for hasMultipleUserStores method
     * override this method for handling normal response from hasMultipleUserStores operation
     */
    public void receiveResulthasMultipleUserStores(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.HasMultipleUserStoresResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from hasMultipleUserStores operation
     */
    public void receiveErrorhasMultipleUserStores(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getAllUIPermissions method
     * override this method for handling normal response from getAllUIPermissions operation
     */
    public void receiveResultgetAllUIPermissions(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetAllUIPermissionsResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getAllUIPermissions operation
     */
    public void receiveErrorgetAllUIPermissions(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getRolePermissions method
     * override this method for handling normal response from getRolePermissions operation
     */
    public void receiveResultgetRolePermissions(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetRolePermissionsResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getRolePermissions operation
     */
    public void receiveErrorgetRolePermissions(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for setRoleUIPermission method
     * override this method for handling normal response from setRoleUIPermission operation
     */
    public void receiveResultsetRoleUIPermission() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from setRoleUIPermission operation
     */
    public void receiveErrorsetRoleUIPermission(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getAllSharedRoleNames method
     * override this method for handling normal response from getAllSharedRoleNames operation
     */
    public void receiveResultgetAllSharedRoleNames(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetAllSharedRoleNamesResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getAllSharedRoleNames operation
     */
    public void receiveErrorgetAllSharedRoleNames(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getAllRolesNames method
     * override this method for handling normal response from getAllRolesNames operation
     */
    public void receiveResultgetAllRolesNames(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetAllRolesNamesResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getAllRolesNames operation
     */
    public void receiveErrorgetAllRolesNames(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for deleteUser method
     * override this method for handling normal response from deleteUser operation
     */
    public void receiveResultdeleteUser() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from deleteUser operation
     */
    public void receiveErrordeleteUser(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for updateRoleName method
     * override this method for handling normal response from updateRoleName operation
     */
    public void receiveResultupdateRoleName() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from updateRoleName operation
     */
    public void receiveErrorupdateRoleName(Exception e) {
    }

    // No methods generated for meps other than in-out

    /**
     * auto generated Axis2 call back method for addRole method
     * override this method for handling normal response from addRole operation
     */
    public void receiveResultaddRole() {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from addRole operation
     */
    public void receiveErroraddRole(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for listAllUsersWithPermission method
     * override this method for handling normal response from listAllUsersWithPermission operation
     */
    public void receiveResultlistAllUsersWithPermission(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.ListAllUsersWithPermissionResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from listAllUsersWithPermission operation
     */
    public void receiveErrorlistAllUsersWithPermission(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for getUserRealmInfo method
     * override this method for handling normal response from getUserRealmInfo operation
     */
    public void receiveResultgetUserRealmInfo(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.GetUserRealmInfoResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from getUserRealmInfo operation
     */
    public void receiveErrorgetUserRealmInfo(Exception e) {
    }

    /**
     * auto generated Axis2 call back method for listUsers method
     * override this method for handling normal response from listUsers operation
     */
    public void receiveResultlistUsers(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.ListUsersResponse result) {
    }

    /**
     * auto generated Axis2 Error handler
     * override this method for handling error response from listUsers operation
     */
    public void receiveErrorlistUsers(Exception e) {
    }
}
