# Keep runtime-visible metadata used by AndroidX and Kotlin libraries.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room generates database implementation code at compile time. Avoid broad keep rules;
# AndroidX dependencies contribute their own consumer rules.
