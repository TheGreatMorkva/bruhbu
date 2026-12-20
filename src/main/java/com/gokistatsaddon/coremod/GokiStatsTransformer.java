package com.gokistatsaddon.coremod;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import net.minecraft.launchwrapper.IClassTransformer;

/** Narrow bytecode hooks for the four MTweaker settings that GokiStats does not expose. */
public final class GokiStatsTransformer implements IClassTransformer, Opcodes {
    private static final String HOOKS = "com/gokistatsaddon/RuntimeSettings";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || transformedName == null) return basicClass;
        try {
            if ("net.infstudio.goki.common.handlers.CommonHandler".equals(transformedName))
                return report(transformedName, basicClass, patchCommonHandler(basicClass));
            if ("net.infstudio.goki.common.handlers.TickHandler".equals(transformedName))
                return report(transformedName, basicClass, patchTickHandler(basicClass));
            if ("net.infstudio.goki.common.stat.special.leaper.StatStealth".equals(transformedName))
                return report(transformedName, basicClass, patchStealth(basicClass));
            if ("net.infstudio.goki.common.stat.damage.StatFeatherFall".equals(transformedName))
                return report(transformedName, basicClass, patchFeatherFall(basicClass));
            if ("net.infstudio.goki.common.stat.tool.StatMiningMagician".equals(transformedName))
                return report(transformedName, basicClass, patchMiningMagician(basicClass));
        } catch (Throwable t) {
            System.err.println("[MTweaker-GokiStats] Failed to patch " + transformedName + ": " + t);
            t.printStackTrace();
        }
        return basicClass;
    }

    private byte[] report(String name, byte[] original, byte[] transformed) {
        if (original == transformed) System.err.println("[MTweaker-GokiStats] WARNING: no hook applied to " + name + "; target bytecode did not match.");
        else System.out.println("[MTweaker-GokiStats] Applied runtime hooks to " + name);
        return transformed;
    }

    private byte[] patchCommonHandler(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode method = find(node, "playerFall", "(Lnet/minecraftforge/event/entity/living/LivingFallEvent;)V");
        if (method == null) return bytes;
        int count = 0;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LdcInsnNode && ((LdcInsnNode) insn).cst instanceof Double
                    && Math.abs(((Double) ((LdcInsnNode) insn).cst).doubleValue() - 0.1D) < 0.0000001D) {
                method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "featherFallHeightPerLevel", "()D", false));
                count++;
            }
        }
        boolean changed = count != 0;
        MethodNode harvest = find(node, "harvestBlock", "(Lnet/minecraftforge/event/world/BlockEvent$HarvestDropsEvent;)V");
        if (harvest != null) {
            for (AbstractInsnNode insn = harvest.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode && "getApplicableChanceList".equals(((MethodInsnNode) insn).name)) {
                    AbstractInsnNode next = nextReal(insn);
                    if (next instanceof VarInsnNode && next.getOpcode() == ASTORE && ((VarInsnNode) next).var == 7) {
                        InsnList hook = new InsnList();
                        hook.add(new VarInsnNode(ALOAD, 7));
                        hook.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "scaleTreasureChances", "(Lit/unimi/dsi/fastutil/ints/IntList;)V", false));
                        harvest.instructions.insert(next, hook);
                        changed = true;
                    }
                    break;
                }
            }
        }
        return changed ? write(node) : bytes;
    }

    private byte[] patchTickHandler(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode method = find(node, "handleFurnace", "(Lnet/minecraft/entity/player/EntityPlayer;)V");
        if (method == null) return bytes;
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        if (method.localVariables != null) method.localVariables.clear();
        method.instructions.add(new VarInsnNode(ALOAD, 1));
        method.instructions.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "handleFurnace",
                "(Lnet/minecraft/entity/player/EntityPlayer;)V", false));
        method.instructions.add(new InsnNode(RETURN));
        method.maxStack = 1;
        method.maxLocals = 2;
        return write(node);
    }

    private byte[] patchStealth(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode method = find(node, "getSecondaryBonus", "(I)F");
        if (method == null) return bytes;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == FRETURN) {
                method.instructions.insertBefore(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "scaleStealthReaper", "(F)F", false));
                return write(node);
            }
        }
        return bytes;
    }

    private byte[] patchFeatherFall(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode method = find(node, "getSecondaryBonus", "(I)F");
        if (method == null) return bytes;
        int count = 0;
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LdcInsnNode && ((LdcInsnNode) insn).cst instanceof Float
                    && Math.abs(((Float) ((LdcInsnNode) insn).cst).floatValue() - 0.1F) < 0.000001F) {
                method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "featherFallHeightPerLevelFloat", "()F", false));
                count++;
            }
        }
        return count == 0 ? bytes : write(node);
    }


    private byte[] patchMiningMagician(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode method = find(node, "isEffectiveOn", "([Ljava/lang/Object;)Z");
        if (method == null) return bytes;
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        if (method.localVariables != null) method.localVariables.clear();
        method.instructions.add(new InsnNode(ICONST_0));
        method.instructions.add(new InsnNode(IRETURN));
        method.maxStack = 1;
        method.maxLocals = 2;
        return write(node);
    }

    private static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode(ASM5);
        new ClassReader(bytes).accept(node, 0);
        return node;
    }
    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
    private static MethodNode find(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) if (name.equals(m.name) && desc.equals(m.desc)) return m;
        return null;
    }
    private static AbstractInsnNode previousReal(AbstractInsnNode n) {
        AbstractInsnNode p = n.getPrevious();
        while (p != null && (p.getType() == AbstractInsnNode.LABEL || p.getType() == AbstractInsnNode.LINE || p.getType() == AbstractInsnNode.FRAME)) p = p.getPrevious();
        return p;
    }
    private static AbstractInsnNode nextReal(AbstractInsnNode n) {
        AbstractInsnNode p = n.getNext();
        while (p != null && (p.getType() == AbstractInsnNode.LABEL || p.getType() == AbstractInsnNode.LINE || p.getType() == AbstractInsnNode.FRAME)) p = p.getNext();
        return p;
    }
}
