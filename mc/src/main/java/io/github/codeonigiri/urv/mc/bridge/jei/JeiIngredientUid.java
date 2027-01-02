package io.github.codeonigiri.urv.mc.bridge.jei;

final class JeiIngredientUid {
    private JeiIngredientUid() {}

    static String metadata(String typeId, String id, String uid, boolean fluid) {
        if (uid.equals(id) || fluid && (uid.equals("fluid:" + id) || uid.equals(typeId + ":" + id))) {
            return null;
        }
        return typeId + ":" + uid;
    }
}
