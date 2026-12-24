package org.ifolks.generator.bash.launcher;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

import org.ifolks.generator.bash.prompt.ArgumentsPrompter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * This is the entry point of IGEN cli<br>
 * It uses a command resolver that will find a command launcher and get the missing inputs through the corresponding {@link ArgumentsPrompter}
 * @author Nicolas Thibault
 *
 */
public class MainLauncher {
	
	/*
	 * logger
	 */
	private static final Logger logger = LoggerFactory.getLogger(MainLauncher.class);
	
	public static void main(String[] args) {
		int exitCode = run(args);
		if (exitCode != 0) {
			System.exit(exitCode);
		}
	}

	public static int run(String[] args) {

		if (args == null || args.length == 0 || args[0] == null || args[0].isBlank()) {
			HelpLauncher.run(null);
			return 0;
		}

		String command = args[0];
		if ("help".equalsIgnoreCase(command) || "--help".equals(command) || "-h".equals(command)) {
			HelpLauncher.run(null);
			return 0;
		}

		if (args.length < 2) {
			HelpLauncher.run(null);
			return 1;
		}

		try {
			Launchers launcher = LauncherResolver.resolveLauncher(command);

			String[] launcherArgs;
			if (launcher.getPrompterClass() != null) {
				ArgumentsPrompter prompter = launcher.getPrompterClass().getConstructor().newInstance();
				List<String> argList = prompter.promptForArguments();

				launcherArgs = new String[argList.size() + 1];
				launcherArgs[0] = args[1];
				for (int i = 0; i < argList.size(); i++) {
					launcherArgs[i + 1] = argList.get(i);
				}
			} else {
				launcherArgs = new String[args.length - 1];
				for (int i = 0; i < args.length - 1; i++) {
					launcherArgs[i] = args[i + 1];
				}
			}
			Object result = launcher.getLauncherClass().getMethod("run", String[].class).invoke(null, new Object[] { launcherArgs });
			return result instanceof Integer ? (Integer) result : 0;
		} catch (IllegalAccessException | IllegalArgumentException
				| InvocationTargetException | NoSuchMethodException
				| SecurityException | InstantiationException e) {
			Throwable cause = (e instanceof InvocationTargetException && e.getCause() != null) ? e.getCause() : e;
			logger.error("failed to launch command " + command + " : " + cause.getMessage(), cause);
			return 1;
		}
	}
}
