package app.example.patches

import app.reseam.patcher.extensions.InstructionExtensions.addInstructions
import app.reseam.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation

@Suppress("unused")
val blockScreenCapturePatch = bytecodePatch(
    name = "Universal Block Screen Capture",
    description = "บังคับปิดการแคปหน้าจอและอัดวิดีโอหน้าจอทุกส่วนของแอป"
) {
    execute {
        val activityClasses = mutableSetOf(
            "Landroid/app/Activity;",
            "Landroidx/activity/ComponentActivity;",
            "Landroidx/fragment/app/FragmentActivity;",
            "Landroidx/appcompat/app/AppCompatActivity;"
        )

        val dialogClasses = mutableSetOf(
            "Landroid/app/Dialog;",
            "Landroid/app/AlertDialog;",
            "Landroidx/appcompat/app/AlertDialog;",
            "Landroidx/fragment/app/DialogFragment;",
            "Lcom/google/android/material/bottomsheet/BottomSheetDialog;"
        )

        var foundNew: Boolean
        do {
            foundNew = false
            classes.forEach { classDef ->
                if (classDef.superclass in activityClasses && classDef.type !in activityClasses) {
                    activityClasses.add(classDef.type)
                    foundNew = true
                }
                if (classDef.superclass in dialogClasses && classDef.type !in dialogClasses) {
                    dialogClasses.add(classDef.type)
                    foundNew = true
                }
            }
        } while (foundNew)

        classes.forEach { classDef ->
            val isActivity = classDef.superclass in activityClasses
            val isDialog = classDef.superclass in dialogClasses

            if (isActivity || isDialog) {
                val proxy = proxy(classDef)
                val targetMethod = proxy.mutableClass.methods.firstOrNull {
                    it.name == "onCreate" && it.parameterTypes == listOf("Landroid/os/Bundle;")
                }

                targetMethod?.implementation?.let { impl ->
                    val returnIndex = impl.instructions.indexOfLast {
                        it.opcode == Opcode.RETURN_VOID
                    }

                    if (returnIndex != -1) {
                        val mutableImpl = impl as MutableMethodImplementation
                        if (mutableImpl.registerCount < 3) {
                            mutableImpl.registerCount = 3
                        }

                        val ownerClass = if (isActivity) "Landroid/app/Activity;" else "Landroid/app/Dialog;"

                        targetMethod.addInstructions(
                            returnIndex,
                            """
                                invoke-virtual {p0}, $ownerClass->getWindow()Landroid/view/Window;
                                move-result-object v0
                                if-eqz v0, :skip_flag
                                const/16 v1, 0x2000
                                invoke-virtual {v0, v1, v1}, Landroid/view/Window;->setFlags(II)V
                                :skip_flag
                                nop
                            """.trimIndent()
                        )
                    }
                }
            }
        }
    }
}
