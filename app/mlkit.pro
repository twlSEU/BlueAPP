# ML Kit discovers these classes from manifest metadata and instantiates them
# reflectively. Keeping the class name alone loses <init>() in R8 full mode.
-keep class com.google.mlkit.** implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
    public java.util.List getComponents();
}
