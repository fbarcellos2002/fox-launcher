# Regras de otimização R8 do Fox Launcher
# Remove logs de debug na build de release para menor uso de memória e APK mais leve
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Mantém compatibilidade com reflection segura usada para expandir a barra de notificações
-keepclassmembers class android.app.StatusBarManager {
    public void expandNotificationsPanel();
}
