package org.wso2.iot.agent.beans;

import android.accounts.Account;

import org.json.JSONArray;

import java.util.List;

public class AccountRestriction {
    private JSONArray restrictedConditionList;
    private List<Account> allowAccountList;
    private List<Account> disallowAccountList;

    public JSONArray getRestrictedConditionList() {
        return restrictedConditionList;
    }

    public void setRestrictedConditionList(JSONArray restrictedConditionList) {
        this.restrictedConditionList = restrictedConditionList;
    }

    public List<Account> getAllowAccountList() {
        return allowAccountList;
    }

    public void setAllowAccountList(List<Account> allowAccountList) {
        this.allowAccountList = allowAccountList;
    }

    public List<Account> getDisallowAccountList() {
        return disallowAccountList;
    }

    public void setDisallowAccountList(List<Account> disallowAccountList) {
        this.disallowAccountList = disallowAccountList;
    }
}
