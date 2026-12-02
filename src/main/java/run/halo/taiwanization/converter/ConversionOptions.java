package run.halo.taiwanization.converter;

/**
 * 轉換選項。
 *
 * @param taiwanPhrases 是否套用台灣用語（如：軟件 → 軟體）
 * @param phrasesOnTraditional 原文已是繁體時，是否仍套用台灣用語（預設否，避免誤改台灣作者的用字）
 * @param customTerms 使用者自訂詞彙（優先權最高）
 * @param protectedTerms 不轉換的保護詞（人名、品牌等）
 */
public record ConversionOptions(
    boolean taiwanPhrases,
    boolean phrasesOnTraditional,
    Dictionary customTerms,
    Dictionary protectedTerms
) {
    public static final ConversionOptions DEFAULT =
        new ConversionOptions(true, false, Dictionary.EMPTY, Dictionary.EMPTY);

    public ConversionOptions {
        customTerms = customTerms == null ? Dictionary.EMPTY : customTerms;
        protectedTerms = protectedTerms == null ? Dictionary.EMPTY : protectedTerms;
    }
}
