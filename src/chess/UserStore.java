package chess;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Function: 账号表 —— 注册/查重/校验密码, 一行一个账号: 名字 \t 盐 \t SHA-256(盐+密码) \t 创建时间。
 *  <p>职责边界: 只管文件与密码学, 不碰 UI; 存档仍由 {@link SaveSlotStore} 管, 两边互不依赖。
 *  <p>Caller: LoginScene(注册/登录校验) */
public final class UserStore
{
    private static final Path DIR = Paths.get("saves");
    private static final Path FILE = DIR.resolve("users.dat");
    private static final SecureRandom RANDOM = new SecureRandom();

    private UserStore()
    {
    }

    /** Function: 名字是否存在(去空格、忽略大小写)。 */
    public static boolean exists(String name)
    {
        return entry(name) != null;
    }

    /** Function: 注册新账号; 名字为空、密码短于 4 位、名字已存在都返回 false。 */
    public static boolean register(String name, String password)
    {
        String display = name == null ? "" : name.trim();
        if (display.isEmpty() || password == null || password.length() < 4 || exists(display))
        {
            return false;
        }
        String salt = newSalt();
        String line = display + "\t" + salt + "\t" + hash(salt, password) + "\t" + System.currentTimeMillis() + "\n";
        try
        {
            Files.createDirectories(DIR);
            boolean created = Files.exists(FILE);
            Files.writeString(FILE, line, StandardCharsets.UTF_8,
                    created ? StandardOpenOption.APPEND : StandardOpenOption.CREATE);
            return true;
        }
        catch (IOException e)
        {
            return false;
        }
    }

    /** Function: 校验名字 + 密码; 名字不在表里直接 false。 */
    public static boolean verify(String name, String password)
    {
        String[] saved = entry(name);
        return saved != null && password != null && saved[1].equals(hash(saved[0], password));
    }

    /** Function: 取表里登记时的原始名字(大小写按注册那一刻), 找不到返回 trim 后的入参。 */
    public static String displayName(String name)
    {
        String[] saved = entry(name);
        return saved == null ? (name == null ? "" : name.trim()) : saved[2];
    }

    /** Function: 列出全部账号名(按文件顺序)。 */
    public static List<String> names()
    {
        List<String> out = new ArrayList<>();
        for (String[] row : readAll())
        {
            out.add(row[0]);
        }
        return out;
    }

    /** Function: 读文件里匹配的一行, 返回 {盐, 哈希, 原始名字}; 没有则 null。 */
    private static String[] entry(String name)
    {
        String key = normalize(name);
        if (key.isEmpty())
        {
            return null;
        }
        for (String[] row : readAll())
        {
            if (normalize(row[0]).equals(key))
            {
                return new String[]{row[1], row[2], row[0]};
            }
        }
        return null;
    }

    private static List<String[]> readAll()
    {
        List<String[]> out = new ArrayList<>();
        if (!Files.exists(FILE))
        {
            return out;
        }
        try
        {
            for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8))
            {
                String[] parts = line.split("\t", -1);
                if (parts.length >= 3 && !parts[0].isBlank())
                {
                    out.add(parts);
                }
            }
        }
        catch (IOException e)
        {
            return out;
        }
        return out;
    }

    private static String normalize(String name)
    {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private static String newSalt()
    {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        return hex(bytes);
    }

    private static String hash(String salt, String password)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return hex(digest.digest((salt + password).getBytes(StandardCharsets.UTF_8)));
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    private static String hex(byte[] bytes)
    {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes)
        {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
