package com.snack.etl.mr;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 原生 Hadoop MapReduce 作业：统计原始岗位 JSON 中的技能词频。
 * 输入：HDFS 原始 JSON Lines 文件/目录
 * 输出：HDFS 文本（每行 skill \t count），供 Spark AdsJob 导入 Hive/MySQL
 */
public class SkillWordCountJob {

    public static class SkillMapper extends Mapper<LongWritable, Text, Text, IntWritable> {

        private static final Pattern SKILLS_STRING = Pattern.compile("\"skills\"\\s*:\\s*\"([^\"]*)\"");
        private static final Pattern SKILLS_ARRAY = Pattern.compile("\"skills\"\\s*:\\s*\\[([^\\]]*)\\]");
        private static final Pattern SPLIT = Pattern.compile("[,，;；/|]");
        private static final Pattern TRIM_QUOTES = Pattern.compile("^[\"\\[\\]']+|[\"\\[\\]']+$");

        private final Text outKey = new Text();
        private final IntWritable one = new IntWritable(1);

        @Override
        protected void map(LongWritable key, Text value, Context context) throws IOException, InterruptedException {
            String line = value.toString().trim();
            if (line.isEmpty()) {
                return;
            }
            String skillsRaw = null;
            Matcher stringMatcher = SKILLS_STRING.matcher(line);
            if (stringMatcher.find()) {
                skillsRaw = stringMatcher.group(1);
            } else {
                Matcher arrayMatcher = SKILLS_ARRAY.matcher(line);
                if (arrayMatcher.find()) {
                    skillsRaw = arrayMatcher.group(1);
                }
            }
            if (skillsRaw == null || skillsRaw.trim().isEmpty()) {
                return;
            }

            // 同一岗位内去重（不区分大小写），输出保留首次出现的写法
            Set<String> seen = new HashSet<String>();
            for (String token : SPLIT.split(skillsRaw)) {
                String skill = TRIM_QUOTES.matcher(token).replaceAll("").trim();
                if (skill.isEmpty() || skill.length() > 50) {
                    continue;
                }
                if (seen.add(skill.toLowerCase(Locale.ROOT))) {
                    outKey.set(skill);
                    context.write(outKey, one);
                }
            }
        }
    }

    public static class SumReducer extends Reducer<Text, IntWritable, Text, IntWritable> {
        private final IntWritable result = new IntWritable();

        @Override
        protected void reduce(Text key, Iterable<IntWritable> values, Context context)
                throws IOException, InterruptedException {
            int sum = 0;
            for (IntWritable value : values) {
                sum += value.get();
            }
            result.set(sum);
            context.write(key, result);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: SkillWordCountJob <inputPath> <outputPath>");
            System.exit(2);
        }

        Configuration conf = new Configuration();
        Path inputPath = new Path(args[0]);
        Path outputPath = new Path(args[1]);
        FileSystem fs = outputPath.getFileSystem(conf);
        if (fs.exists(outputPath)) {
            fs.delete(outputPath, true);
        }

        Job job = Job.getInstance(conf, "recruitment-skill-wordcount");
        job.setJarByClass(SkillWordCountJob.class);
        job.setMapperClass(SkillMapper.class);
        job.setCombinerClass(SumReducer.class);
        job.setReducerClass(SumReducer.class);
        job.setMapOutputKeyClass(Text.class);
        job.setMapOutputValueClass(IntWritable.class);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(IntWritable.class);
        job.setNumReduceTasks(1);

        FileInputFormat.addInputPath(job, inputPath);
        FileOutputFormat.setOutputPath(job, outputPath);

        boolean success = job.waitForCompletion(true);
        System.exit(success ? 0 : 1);
    }
}
