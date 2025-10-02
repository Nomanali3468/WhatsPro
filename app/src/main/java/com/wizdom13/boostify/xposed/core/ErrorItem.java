package com.wizdom13.boostify.xposed.core;

public class ErrorItem {
    private String pluginName;
    private String moduleVersion;
    private String whatsAppVersion;
    private String message;
    private String error;

    public String getPluginName() { return pluginName; }
    public void setPluginName(String pluginName) { this.pluginName = pluginName; }

    public String getModuleVersion() { return moduleVersion; }
    public void setModuleVersion(String moduleVersion) { this.moduleVersion = moduleVersion; }

    public String getWhatsAppVersion() { return whatsAppVersion; }
    public void setWhatsAppVersion(String whatsAppVersion) { this.whatsAppVersion = whatsAppVersion; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getError() { return error; }
    public void setError(String error) { this.error = error; }

    @Override public String toString() {
        return "pluginName='" + pluginName + '\'' +
               "\nmoduleVersion='" + moduleVersion + '\'' +
               "\nwhatsAppVersion='" + whatsAppVersion + '\'' +
               "\nMessage=" + message +
               "\nerror='" + error + '\'';
    }
}
