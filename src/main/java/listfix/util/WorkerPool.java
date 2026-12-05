package listfix.util;

import java.util.concurrent.Callable;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.function.Supplier;

/**
 * Thread pool for CPU-intensive background work, like repairing a playlist or searching for closest matches.
 * The pool leaves one processor to the rest of the system, and its threads run below normal priority,
 * to keep the computer responsive while the work is in progress.
 */
public final class WorkerPool
{
  public static final String THREAD_NAME_PREFIX = "listfix-worker-";

  private static final ForkJoinPool pool = new ForkJoinPool(
    getParallelism(Runtime.getRuntime().availableProcessors()), WorkerPool::newThread, null, false);

  private WorkerPool()
  {
  }

  /**
   * Returns the number of worker threads to use on a system with the given number of processors.
   */
  static int getParallelism(int availableProcessors)
  {
    return Math.max(1, availableProcessors - 1);
  }

  /**
   * Returns the number of worker threads of the pool.
   */
  public static int getParallelism()
  {
    return pool.getParallelism();
  }

  private static ForkJoinWorkerThread newThread(ForkJoinPool pool)
  {
    ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
    thread.setName(THREAD_NAME_PREFIX + thread.getPoolIndex());
    thread.setPriority(Thread.NORM_PRIORITY - 1);
    return thread;
  }

  /**
   * Runs the task in the pool and waits for the result.
   * A parallel stream started by the task is processed by the threads of this pool, instead of the common pool.
   */
  public static <T> T invoke(Supplier<T> task)
  {
    return pool.invoke(ForkJoinTask.adapt((Callable<T>) task::get));
  }
}
