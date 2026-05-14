package com.mldong.generator;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.template.TemplateUtil;
import cn.hutool.setting.Setting;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.DataSourceConfig;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.config.builder.Controller;
import com.baomidou.mybatisplus.generator.config.builder.Entity;
import com.baomidou.mybatisplus.generator.config.builder.Mapper;
import com.baomidou.mybatisplus.generator.config.builder.Service;
import com.baomidou.mybatisplus.generator.config.po.LikeTable;
import com.baomidou.mybatisplus.generator.config.po.TableInfo;
import com.baomidou.mybatisplus.generator.config.rules.DateType;
import com.baomidou.mybatisplus.generator.config.rules.DbColumnType;
import com.baomidou.mybatisplus.generator.fill.Column;
import com.baomidou.mybatisplus.generator.fill.Property;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * 代码生成器
 * 支持两种使用方式：
 * 1. 无参数模式（默认）：读取 gencode.setting 配置文件（适合 IDE 右键运行）
 * 2. 命令行参数模式：通过命令行参数传入配置（适合 AI 自动化调用）
 *
 * 命令行参数使用方式：
 * mvn exec:java -Dexec.mainClass="com.mldong.generator.CodeGenerator" -Dexec.args="-url jdbc:mysql://host:3306/db -user root -pass password -module sys -tables sys_user,sys_role -prefix sys_"
 *
 * 参数说明：
 *   -url, --url        数据库连接URL（必填）
 *   -user, --user      数据库用户名（必填）
 *   -pass, --pass      数据库密码（必填）
 *   -driver, --driver  JDBC驱动类名（可选，默认 com.mysql.cj.jdbc.Driver）
 *   -module, --module  模块名，如 sys、biz、dev（必填）
 *   -tables, --tables  表名称，多张表用逗号分隔，支持模糊匹配如 sys_user%（必填）
 *   -prefix, --prefix  表前缀，生成类名时自动去掉（可选）
 *   -author, --author  作者名（可选，默认 mldong）
 *   -override, --override  覆盖配置，逗号分隔，如 entity,mapper,service,controller,param,pageParam,vo（可选，默认只覆盖entity）
 *
 * @author mldong
 * @date 2023/9/20
 */
public class CodeGenerator {
    public static void main(String[] args) {
        Setting setting;
        String dbUrl, dbUsername, dbPassword;
        String projectRootDir;

        // 判断是否使用命令行参数模式
        if (args != null && args.length > 0) {
            // 命令行参数模式
            CommandLineArgs cmdArgs = parseArgs(args);

            if (cmdArgs == null || StrUtil.isBlank(cmdArgs.url) || StrUtil.isBlank(cmdArgs.username) || StrUtil.isBlank(cmdArgs.module) || StrUtil.isBlank(cmdArgs.tables)) {
                System.err.println("错误: 缺少必要的参数");
                System.err.println("使用方式: mvn exec:java -Dexec.mainClass=\"com.mldong.generator.CodeGenerator\" -Dexec.args=\"-url jdbc:mysql://host:3306/db -user root -pass password -module sys -tables sys_user,sys_role -prefix sys_\"");
                System.exit(1);
            }

            projectRootDir = new File(System.getProperty("user.dir")).getParent();
            setting = buildSettingFromArgs(cmdArgs);
            dbUrl = cmdArgs.url;
            dbUsername = cmdArgs.username;
            dbPassword = cmdArgs.password;

            System.out.println("========================================");
            System.out.println("  代码生成器 - 命令行参数模式");
            System.out.println("========================================");
            System.out.println("模块: " + cmdArgs.module);
            System.out.println("表: " + cmdArgs.tables);
            System.out.println();
        } else {
            // 配置文件模式（默认）
            setting = new Setting("gencode.setting");
            dbUrl = setting.get("db.url");
            dbUsername = setting.get("db.username");
            dbPassword = setting.get("db.password");

            // 智能识别项目根目录
            projectRootDir = resolveProjectRoot(setting);

            System.out.println("========================================");
            System.out.println("  代码生成器 - 配置文件模式");
            System.out.println("========================================");
            System.out.println("项目根目录: " + projectRootDir);
            System.out.println("数据库: " + dbUrl);
            System.out.println();
        }

        FastAutoGenerator.create(
                        new DataSourceConfig.Builder(dbUrl, dbUsername, dbPassword)
                ).globalConfig(builder -> {
                    builder.author(setting.get("author")) // 设置作者
                            .enableSpringdoc() // 开启 springdoc 模式
                            .disableOpenDir() // 禁止打开目录
                            .dateType(DateType.ONLY_DATE)
                            .outputDir(projectRootDir); // 指定输出目录
                })
                .packageConfig(builder -> {
                    Map<OutputFile,String> pathInfo = new HashMap<>();
                    // 实体类输出
                    pathInfo.put(OutputFile.entity, projectRootDir+"/"+ TemplateUtil.createEngine().getTemplate(setting.get("entityOutPath")).render(setting));
                    pathInfo.put(OutputFile.mapper, projectRootDir+"/"+ TemplateUtil.createEngine().getTemplate(setting.get("mapperOutPath")).render(setting));
                    pathInfo.put(OutputFile.xml, projectRootDir+"/"+ TemplateUtil.createEngine().getTemplate(setting.get("mapperXmlOutPath")).render(setting));
                    pathInfo.put(OutputFile.service, projectRootDir+"/"+ TemplateUtil.createEngine().getTemplate(setting.get("serviceOutPath")).render(setting));
                    pathInfo.put(OutputFile.serviceImpl, projectRootDir+"/"+ TemplateUtil.createEngine().getTemplate(setting.get("serviceImplOutPath")).render(setting));
                    pathInfo.put(OutputFile.controller, projectRootDir+"/"+ TemplateUtil.createEngine().getTemplate(setting.get("controllerOutPath")).render(setting));
                    pathInfo.put(OutputFile.other,projectRootDir+"/");
                    builder.parent(setting.get("packageParent")) // 设置父包名
                            .xml("mapper.mapping")
                            .moduleName(setting.get("moduleName"))
                            .pathInfo(pathInfo);
                })
                .strategyConfig(builder -> {
                    String tableName = setting.get("tableName");
                    if(tableName.endsWith("%")) {
                        builder.likeTable(new LikeTable(tableName)); // 模糊查询
                    } else {
                        Arrays.stream(tableName.split(",")).forEach(item->{
                            builder.addInclude(item); // 设置需要生成的表名
                        });
                    }
                    builder.addTablePrefix(setting.get("tablePrefix")); // 设置过滤表前缀
                    // 实体类生成策略配置
                    Entity.Builder entityBuilder = builder.entityBuilder()
                            .enableLombok() // 启用lombok
                            .logicDeleteColumnName("is_deleted")
                            .addTableFills(
                                    new Column("create_time", FieldFill.INSERT),
                                    new Property("createUser", FieldFill.INSERT),
                                    new Property("updateTime", FieldFill.INSERT_UPDATE),
                                    new Property("updateUser", FieldFill.INSERT_UPDATE),
                                    new Property("isDeleted", FieldFill.INSERT)
                            )
                            .idType(IdType.ASSIGN_ID); // 配置主键策略
                    if(Convert.toBool(setting.get("entityFileOverride"), true)) {
                        entityBuilder.fileOverride();
                    }
                    // mapper生成策略配置
                    Mapper.Builder mapperBuilder = builder.mapperBuilder()
                            .enableMapperAnnotation(); // 启用@Mapper注解
                    if(Convert.toBool(setting.get("mapperFileOverride"), false)) {
                        mapperBuilder.fileOverride();
                    }
                    // service生成策略配置
                    Service.Builder serviceBuilder = builder.serviceBuilder()
                            .formatServiceFileName("%sService");// 文件命名规则
                    if(Convert.toBool(setting.get("serviceFileOverride"), false)) {
                        serviceBuilder.fileOverride();
                    }
                    // controller生成策略配置
                    Controller.Builder controllerBuilder = builder.controllerBuilder();
                    if(Convert.toBool(setting.get("controllerFileOverride"), false)) {
                        controllerBuilder.fileOverride();
                    }
                })
                .templateEngine(new EnhanceFreemarkerTemplateEngine()) // 使用Freemarker引擎模板，默认的是Velocity引擎模板
                .injectionConfig(consumer -> {
                    Map<String, String> customFile = new HashMap<>();
                    // DTO
                    customFile.put("Param.java", "/templates/param.java.ftl");
                    customFile.put("PageParam.java","/templates/pageParam.java.ftl");
                    customFile.put("VO.java","/templates/vo.java.ftl");
                    Map<String,Object> customMap = new HashMap<>();
                    customMap.put("g",setting);
                    customMap.put("Param.javaFileOverride",setting.get("paramFileOverride"));
                    customMap.put("PageParam.javaFileOverride",setting.get("pageParamFileOverride"));
                    customMap.put("VO.javaFileOverride",setting.get("voFileOverride"));
                    consumer.customMap(customMap);
                    consumer.customFile(customFile);
                    consumer.beforeOutputFile(new BiConsumer<TableInfo, Map<String, Object>>() {
                        @Override
                        public void accept(TableInfo tableInfo, Map<String, Object> map) {
                            tableInfo.getFields().forEach(tableField->{
                                if(CollectionUtil.newArrayList("Year","Boolean").contains(tableField.getPropertyType())) {
                                    tableField.setPropertyName(tableField.getPropertyName(), DbColumnType.INTEGER);
                                }
                                if(CollectionUtil.newArrayList("Blob").contains(tableField.getPropertyType())) {
                                    tableField.setPropertyName(tableField.getPropertyName(), DbColumnType.BYTE_ARRAY);
                                }
                            });
                        }
                    });
                })
                .execute();
    }

    /**
     * 智能解析项目根目录
     * 支持两种运行方式：
     * 1. IDE 右键运行：user.dir 已经是项目根目录
     * 2. Maven 命令行运行：user.dir 是 mldong-generator 目录，需要向上一级
     * 
     * 解析逻辑：
     * - 如果配置文件中有 targetProject 配置，直接使用
     * - 否则检查当前目录是否包含 pom.xml 和 mldong-admin 目录
     *   - 如果是，则当前目录就是项目根目录
     *   - 如果不是，则向上一级查找
     */
    private static String resolveProjectRoot(Setting setting) {
        // 优先使用配置文件中的 targetProject
        String configuredPath = setting.getStr("targetProject");
        if (StrUtil.isNotBlank(configuredPath)) {
            return configuredPath;
        }

        String currentDir = System.getProperty("user.dir");
        File currentDirFile = new File(currentDir);

        // 检查当前目录是否是项目根目录（包含 pom.xml 和 mldong-admin 目录）
        File pomFile = new File(currentDir, "pom.xml");
        File adminDir = new File(currentDir, "mldong-admin");

        if (pomFile.exists() && adminDir.exists()) {
            // 当前目录就是项目根目录（IDE 运行）
            return currentDir;
        } else {
            // 当前目录是 mldong-generator，需要向上一级（Maven 命令行运行）
            String parentDir = currentDirFile.getParent();
            if (parentDir != null) {
                File parentPomFile = new File(parentDir, "pom.xml");
                File parentAdminDir = new File(parentDir, "mldong-admin");
                if (parentPomFile.exists() && parentAdminDir.exists()) {
                    return parentDir;
                }
            }
            // 如果都找不到，返回当前目录（降级处理）
            return currentDir;
        }
    }

    /**
     * 解析命令行参数
     */
    private static CommandLineArgs parseArgs(String[] args) {
        CommandLineArgs cmdArgs = new CommandLineArgs();
        cmdArgs.author = "mldong"; // 默认作者
        cmdArgs.override = "entity"; // 默认只覆盖entity
        cmdArgs.driver = "com.mysql.cj.jdbc.Driver"; // 默认驱动

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-url":
                case "--url":
                    if (i + 1 < args.length) cmdArgs.url = args[++i];
                    break;
                case "-user":
                case "--user":
                    if (i + 1 < args.length) cmdArgs.username = args[++i];
                    break;
                case "-pass":
                case "--pass":
                    if (i + 1 < args.length) cmdArgs.password = args[++i];
                    break;
                case "-driver":
                case "--driver":
                    if (i + 1 < args.length) cmdArgs.driver = args[++i];
                    break;
                case "-module":
                case "--module":
                    if (i + 1 < args.length) cmdArgs.module = args[++i];
                    break;
                case "-tables":
                case "--tables":
                    if (i + 1 < args.length) cmdArgs.tables = args[++i];
                    break;
                case "-prefix":
                case "--prefix":
                    if (i + 1 < args.length) cmdArgs.prefix = args[++i];
                    break;
                case "-author":
                case "--author":
                    if (i + 1 < args.length) cmdArgs.author = args[++i];
                    break;
                case "-override":
                case "--override":
                    if (i + 1 < args.length) cmdArgs.override = args[++i];
                    break;
            }
        }

        return cmdArgs;
    }

    /**
     * 从命令行参数构建 Setting 对象
     */
    private static Setting buildSettingFromArgs(CommandLineArgs cmdArgs) {
        Setting setting = new Setting();
        setting.set("author", cmdArgs.author);
        setting.set("packageParent", "com.mldong.modules");
        setting.set("basePackage", "com.mldong");
        setting.set("moduleName", cmdArgs.module);
        setting.set("tableName", cmdArgs.tables);
        setting.set("tablePrefix", cmdArgs.prefix != null ? cmdArgs.prefix : "");

        // 解析覆盖配置
        String[] overrides = cmdArgs.override.split(",");
        setting.set("entityFileOverride", String.valueOf(Arrays.asList(overrides).contains("entity")));
        setting.set("mapperFileOverride", String.valueOf(Arrays.asList(overrides).contains("mapper")));
        setting.set("serviceFileOverride", String.valueOf(Arrays.asList(overrides).contains("service")));
        setting.set("controllerFileOverride", String.valueOf(Arrays.asList(overrides).contains("controller")));
        setting.set("paramFileOverride", String.valueOf(Arrays.asList(overrides).contains("param")));
        setting.set("pageParamFileOverride", String.valueOf(Arrays.asList(overrides).contains("pageParam")));
        setting.set("voFileOverride", String.valueOf(Arrays.asList(overrides).contains("vo")));

        // 输出目录配置
        String moduleName = cmdArgs.module;
        setting.set("entityOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/entity");
        setting.set("paramOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/dto");
        setting.set("pageParamOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/dto");
        setting.set("voOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/vo");
        setting.set("mapperOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/mapper");
        setting.set("mapperXmlOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/mapper/mapping");
        setting.set("serviceOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/service");
        setting.set("serviceImplOutPath", "mldong-core/mldong-${moduleName}-core/src/main/java/com/mldong/modules/${moduleName}/service/impl");
        setting.set("controllerOutPath", "mldong-admin/src/main/java/com/mldong/modules/${moduleName}/controller");
        setting.set("defaultFields", "createTime,createUser,updateTime,updateUser,isDeleted");

        return setting;
    }

    /**
     * 命令行参数类
     */
    private static class CommandLineArgs {
        String url;
        String username;
        String password;
        String driver;
        String module;
        String tables;
        String prefix;
        String author;
        String override;
    }
}
